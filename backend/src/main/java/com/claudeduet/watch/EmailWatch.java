package com.claudeduet.watch;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolPolicy.Caller;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.EmailWatchState;
import com.claudeduet.persistence.EmailWatchStateRepository;
import com.claudeduet.persistence.FoundEmail;
import com.claudeduet.persistence.FoundEmailRepository;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.routing.WorkflowRegistry;
import com.claudeduet.skills.SkillService;
import com.claudeduet.skills.SkillSession;
import com.claudeduet.watch.AppMessages.Kind;
import com.claudeduet.watch.AppMessages.Message;
import com.claudeduet.watch.Report.GmailFailed;
import com.claudeduet.watch.WatchText.Problem;
import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.EmailPriorities;
import com.claudeduet.workflows.EmailPriorities.Rules;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

/**
 * One check for new email, in fixed steps: find, rank, report what is urgent. Everything that waits is in the database, so
 * a check that was stopped goes on with the next one. Contract: specs/014-email-watch/contracts/watch.md
 */
@Component
public class EmailWatch {

	public enum Result {

		DONE,
		/** There is more to do at once. */
		MORE,
		/** Something failed and should be tried again after a while. */
		RETRY

	}

	private static final int MAX_RESULTS = 20;

	/** The most for one call of the model, and for one message. */
	private static final int GROUP = 20;

	private static final int CATCH_UP_SEARCHES = 5;

	private static final int MAX_SEARCHES = 40;

	/** Gmail may show an email a little later than it was received. */
	private static final Duration OVERLAP = Duration.ofMinutes(2);

	private static final Duration LONGEST_LOOK_BACK = Duration.ofHours(24);

	private static final Duration KEEP_DONE = Duration.ofDays(1);

	private static final String SKILL = "morning-brief";

	private static final Executor THREADS = Thread::startVirtualThread;

	private final AppMessages messages;

	private final ToolExecutor tools;

	private final EmailPriorities priorities;

	private final KeptEmails kept;

	private final SkillService skills;

	private final ModelCallRecorder recorder;

	private final RunBudgets budgets;

	private final FoundEmailRepository found;

	private final EmailWatchStateRepository states;

	private final TransactionTemplate transaction;

	private final Duration searchAgain;

	private final ZoneId zone;

	EmailWatch(AppMessages messages, ToolExecutor tools, EmailPriorities priorities, KeptEmails kept, SkillService skills,
			ModelCallRecorder recorder, RunBudgets budgets, FoundEmailRepository found, EmailWatchStateRepository states,
			TransactionTemplate transaction, @Value("${app.watch.search-again}") Duration searchAgain,
			@Value("${app.time-zone}") String zone) {
		this.messages = messages;
		this.tools = tools;
		this.priorities = priorities;
		this.kept = kept;
		this.skills = skills;
		this.recorder = recorder;
		this.budgets = budgets;
		this.found = found;
		this.states = states;
		this.transaction = transaction;
		this.searchAgain = searchAgain;
		this.zone = UserClock.of(zone).getZone();
	}

	/**
	 * Looks for new email. The very first check only remembers its time.
	 * @param catchUp the app was not listening for a while, so only urgent email is reported
	 * @param signal Gmail said that something changed, so an empty search is repeated once
	 */
	public Result check(UUID userId, Instant now, boolean catchUp, boolean signal) {
		return messages.alone(() -> new Check(userId, now, catchUp).run(signal));
	}

	/** Needed before {@link #report} when there was no check yet. Changes nothing when the watch has started already. */
	void start(UUID userId, Instant now) {
		states.start(userId, now);
	}

	/** Tells the user about a failure outside a check, once until it has worked again. Says nothing after a disconnect. */
	void report(UUID userId, Problem problem, Instant now) {
		messages.alone(() -> new Check(userId, now, false).notice(List.of(), List.of(), problem));
	}

	/** After this a new failure of the same kind is reported again. */
	void works(UUID userId, Problem... problems) {
		states.clearErrorCode(userId, List.of(problems).stream().map(Problem::name).toList());
	}

	/** One result of a search. */
	private record Page(JsonNode records, boolean more) {

		private Instant oldest() {
			return records.valueStream().map(Page::date).filter(date -> date != null).min(Instant::compareTo).orElse(null);
		}

		private static Instant date(JsonNode record) {
			try {
				return OffsetDateTime.parse(record.path("metadata").path("date").asString("")).toInstant();
			}
			catch (DateTimeException ex) {
				return null;
			}
		}

	}

	private final class Check {

		private final UUID userId;

		private final Instant now;

		private final boolean catchUp;

		private final WatchText text;

		private Run run;

		private int searches;

		/** Whether email is left that this check did not look at. */
		private boolean more;

		private boolean askedModel;

		private Problem problem;

		/** What a notice has to say besides a failure. */
		private final List<String> notes = new ArrayList<>();

		private Check(UUID userId, Instant now, boolean catchUp) {
			this.userId = userId;
			this.now = now.truncatedTo(ChronoUnit.SECONDS);
			this.catchUp = catchUp;
			this.text = messages.text(userId);
		}

		private Result run(boolean signal) {
			messages.endInterrupted(userId);
			found.deleteDoneBefore(userId, now.minus(KEEP_DONE));
			EmailWatchState state = states.findById(userId).orElse(null);
			if (state == null) {
				states.start(userId, now);
				return Result.DONE;
			}
			if (catchUp) {
				found.onlyUrgentFrom(userId);
			}
			run = messages.start(userId, Kind.CHECK, now);
			boolean said = false;
			List<FoundEmail> notJudged = List.of();
			try {
				search(state, signal);
				rank();
				said = reportUrgent();
				notJudged = found.findOf(userId, List.of(FoundEmail.Status.FAILED)).stream().filter(FoundEmail::isUrgentOnly).toList();
			}
			catch (GmailFailed ex) {
				problem = ex.problem();
			}
			if (!said) {
				endQuietly();
			}
			try {
				notice(notes, notJudged, problem);
			}
			catch (GmailFailed ex) {
				problem = ex.problem();
			}
			return (problem != null) ? Result.RETRY : more ? Result.MORE : Result.DONE;
		}

		private void endQuietly() {
			if (problem == Problem.MODEL) {
				messages.end(run, Status.FAILED, "MODEL_FAILED");
			}
			else if (problem != null) {
				messages.end(run, Status.FAILED, "RETRIEVAL_FAILED");
			}
			else if (askedModel) {
				messages.end(run, Status.COMPLETED, AppMessages.NOTHING_URGENT);
			}
			else {
				messages.discard(run, searches);
			}
		}

		// Step 1: find

		private void search(EmailWatchState state, boolean signal) {
			Instant dayAgo = now.minus(LONGEST_LOOK_BACK);
			Instant from = later(state.getCheckedUntil().minus(OVERLAP), later(state.getStartedAt(), dayAgo))
				.truncatedTo(ChronoUnit.SECONDS);
			int added = catchUp ? searchNewestFirst(from) : searchOldestFirst(from, now);
			if (signal && !catchUp && added == 0) {
				pause();
				searchOldestFirst(from, now.plus(searchAgain));
			}
			if (state.getCheckedUntil().isBefore(dayAgo)) {
				notes.add(text.notWatched(state.getCheckedUntil(), dayAgo, zone));
			}
			works(userId, Problem.GMAIL, Problem.SIGN_IN);
		}

		/** The newest emails count most, and the rest is not read. */
		private int searchNewestFirst(Instant from) {
			int added = 0;
			Instant to = null;
			for (int i = 0; i < CATCH_UP_SEARCHES; i++) {
				Page page = page(from, to);
				added += save(page, null);
				Instant oldest = page.oldest();
				if (!page.more() || oldest == null || !oldest.isAfter(from) || oldest.equals(to)) {
					break;
				}
				to = oldest.truncatedTo(ChronoUnit.SECONDS);
				if (i == CATCH_UP_SEARCHES - 1) {
					notes.add(text.tooMany());
				}
			}
			states.setCheckedUntil(userId, now);
			return added;
		}

		/**
		 * A search gives only the newest emails. So when there are more, the period is halved until its older part gives all
		 * of them. Stops after the first part with a new email; the next check goes on from there.
		 */
		private int searchOldestFirst(Instant from, Instant end) {
			more = false;
			Instant to = null;
			while (searches < MAX_SEARCHES) {
				Page page = page(from, to);
				long seconds = Duration.between(from, (to != null) ? to : end).toSeconds();
				if (page.more() && seconds > 1) {
					to = from.plusSeconds(seconds / 2);
					continue;
				}
				int added = save(page, (to != null) ? to : end);
				if (to == null) {
					return added;
				}
				if (added > 0) {
					more = true;
					return added;
				}
				from = to;
				to = null;
			}
			more = true;
			return 0;
		}

		private Page page(Instant from, Instant to) {
			searches++;
			Map<String, Object> period = (to == null) ? Map.of("from", iso(from), "max_results", MAX_RESULTS)
					: Map.of("from", iso(from), "to", iso(to), "max_results", MAX_RESULTS);
			ToolResult result = tools.call(run.getId(), Caller.WATCH, ToolDefinitions.GMAIL_SEARCH, period, null);
			if (result.error()) {
				throw new GmailFailed(result.errorCode());
			}
			return new Page(result.content().path("records"), result.content().path("more_available").asBoolean());
		}

		private String iso(Instant time) {
			return time.atZone(zone).toOffsetDateTime().toString();
		}

		/** {@code until} is null when the time is saved later. */
		private int save(Page page, Instant until) {
			return transaction.execute(state -> {
				int added = 0;
				for (JsonNode record : page.records()) {
					String id = record.path("source_id").asString().replaceFirst("^gmail:", "");
					added += found.add(userId, id, Page.date(record), now, catchUp);
				}
				if (until != null) {
					states.setCheckedUntil(userId, until);
				}
				return added;
			});
		}

		private void pause() {
			try {
				Thread.sleep(searchAgain);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException("The app is stopping", ex);
			}
		}

		// Step 2: rank

		private void rank() {
			List<FoundEmail> fresh = found.findOf(userId, List.of(FoundEmail.Status.NEW));
			for (int start = 0; start < fresh.size(); start += GROUP) {
				if (start > 0) {
					if (!catchUp) {
						more = true;
						return;
					}
					// One run for each group, so that each keeps the limits of a run
					endQuietly();
					askedModel = false;
					run = messages.start(userId, Kind.CHECK, now);
				}
				rank(fresh.subList(start, Math.min(fresh.size(), start + GROUP)));
				if (problem != null) {
					return;
				}
			}
		}

		private void rank(List<FoundEmail> group) {
			ModelCallListener listener = recorder.forRun(run.getId());
			RunBudget budget = budgets.start();
			SkillSession skill = skills.start(run.getId(), listener);
			skill.selectForWorkflow(WorkflowRegistry.EMAIL_CHECK, SKILL);
			skill.load();
			Rules rules = priorities.rules(skill, now.atZone(zone).toLocalDate());

			Map<String, FoundEmail> byLabel = IntStream.range(0, group.size())
				.boxed()
				.collect(Collectors.toMap(i -> "E" + (i + 1), group::get));
			List<Mail> known = IntStream.range(0, group.size())
				.mapToObj(i -> new Mail("E" + (i + 1), "gmail:" + group.get(i).getGmailMessageId(), null, null, null, "", false, null))
				.toList();
			List<Mail> opened = priorities.open(userId, known, rules, id -> CompletableFuture
				.supplyAsync(() -> budget.inBranch(() -> read(id)), THREADS));
			List<String> left = opened.stream().map(Mail::label).toList();
			found.done(ids(byLabel, byLabel.keySet().stream().filter(label -> !left.contains(label)).toList()), null, now);

			// One without its text stays in the list and is tried again
			List<Mail> readable = opened.stream().filter(mail -> mail.opened() || mail.ranking() != null).toList();
			List<Mail> ranked = readable;
			List<Mail> unranked = EmailPriorities.unranked(readable);
			if (!unranked.isEmpty()) {
				askedModel = true;
				ranked = askModel(readable, rules, listener, budget);
				if (ranked == null) {
					found.notRanked(ids(byLabel, unranked.stream().map(Mail::label).toList()));
					problem = Problem.MODEL;
					ranked = readable.stream().filter(mail -> mail.ranking() != null).toList();
				}
				else {
					works(userId, Problem.MODEL);
				}
			}
			found.ranked(ids(byLabel, ranked.stream().map(Mail::label).toList()));
			if (readable.size() < opened.size()) {
				throw new GmailFailed(Code.CONNECTOR_UNAVAILABLE.name());
			}
		}

		/** Null when there is no valid answer. */
		private List<Mail> askModel(List<Mail> emails, Rules rules, ModelCallListener listener, RunBudget budget) {
			Map<String, String> context = Map.of("now", UserClock.describe(now, zone), "meetings", "not read", "request",
					text.question());
			try {
				return priorities.rank(userId, emails, rules, context, zone, listener, budget).orElse(null);
			}
			catch (ModelException ex) {
				return null;
			}
		}

		private static List<UUID> ids(Map<String, FoundEmail> byLabel, List<String> labels) {
			return labels.stream().map(label -> byLabel.get(label).getId()).toList();
		}

		private ToolResult read(String messageId) {
			return Report.read(tools, run, messageId);
		}

		// Step 3: report

		/** @return whether the run became a message */
		private boolean reportUrgent() {
			List<FoundEmail> waiting = found.findOf(userId, List.of(FoundEmail.Status.WAITING));
			Map<String, Ranking> rankings = kept.rankings(userId, waiting.stream().map(FoundEmail::getGmailMessageId).toList());
			List<UUID> lost = new ArrayList<>();
			List<UUID> notUrgent = new ArrayList<>();
			List<FoundEmail> urgent = new ArrayList<>();
			for (FoundEmail email : waiting) {
				Ranking ranking = rankings.get(email.getGmailMessageId());
				if (ranking == null) {
					lost.add(email.getId());
				}
				else if (ranking.priority() == Priority.HIGH) {
					urgent.add(email);
				}
				else if (email.isUrgentOnly()) {
					notUrgent.add(email.getId());
				}
			}
			if (!lost.isEmpty()) {
				found.notRanked(lost);
				more = true;
			}
			found.done(notUrgent, null, now);
			if (urgent.size() > GROUP) {
				more = true;
			}
			Report report = new Report(tools, found, run, now, zone);
			urgent.stream().limit(GROUP).forEach(email -> report.add(email, rankings.get(email.getGmailMessageId())));
			return !report.lines.isEmpty() && messages.say(run, new Message(Status.COMPLETED, AppMessages.URGENT_EMAIL,
					text.urgent(report.lines), report.evidence, report.passages, report.emails, null));
		}

		/**
		 * One message about everything that the user should know besides urgent email.
		 * @param failure said only when it is not the one that the user was told about last
		 */
		private boolean notice(List<String> notes, List<FoundEmail> notJudged, Problem failure) {
			String told = states.findById(userId).map(EmailWatchState::getLastErrorCode).orElse(null);
			Problem fresh = (failure == null || failure.name().equals(told)) ? null : failure;
			if (notes.isEmpty() && notJudged.isEmpty() && fresh == null) {
				return false;
			}
			run = messages.start(userId, Kind.NOTICE, now);
			List<String> parts = new ArrayList<>(notes);
			Report report = new Report(tools, found, run, now, zone);
			GmailFailed unread = null;
			try {
				for (FoundEmail email : notJudged.subList(0, Math.min(notJudged.size(), GROUP))) {
					report.add(email, null);
				}
			}
			catch (GmailFailed ex) {
				// The other parts are said now, and these emails the next time
				unread = ex;
				report = new Report(tools, found, run, now, zone);
			}
			if (!report.lines.isEmpty()) {
				parts.add(text.notJudged(report.lines));
			}
			if (fresh != null) {
				parts.add(text.problem(fresh));
			}
			boolean said = false;
			if (parts.isEmpty()) {
				messages.discard(run, 0);
			}
			else {
				said = messages.say(run, new Message(Status.COMPLETED, AppMessages.WATCH_NOTICE, String.join("\n\n", parts),
						report.evidence, report.passages, report.emails, fresh));
				if (!said) {
					messages.discard(run, 0);
				}
			}
			if (unread != null) {
				throw unread;
			}
			return said;
		}

	}

	private static Instant later(Instant one, Instant other) {
		return one.isAfter(other) ? one : other;
	}

}
