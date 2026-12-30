package com.claudeduet.workflows;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.claudeduet.approval.EventsDraft;
import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.grounding.CompletionCheck;
import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.grounding.CompletionCheck.Found;
import com.claudeduet.grounding.CompletionCheck.Verdict;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassage;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.skills.SkillService;
import com.claudeduet.skills.SkillSession;
import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.BriefFacts.Meeting;
import com.claudeduet.workflows.BriefFacts.Period;
import com.claudeduet.workflows.BriefText.Content;
import com.claudeduet.workflows.BriefWriter.Written;
import com.claudeduet.workflows.MeetingProposals.Kind;
import com.claudeduet.workflows.MeetingProposals.Note;
import com.claudeduet.workflows.MeetingProposals.Proposals;
import com.claudeduet.workflows.MeetingReader.Asked;
import com.claudeduet.workflows.MeetingReader.Source;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/**
 * Prepares the daily brief in five fixed stages: read, facts, rank, write, check. A stage gives its result only when it
 * passed its checks; after a stage that failed nothing runs. Contract:
 * specs/004-daily-brief-skills/contracts/daily-brief.md
 */
@Component
public class BriefWorkflow {

	/** What a registered workflow needs. {@code withCalendar} is false when only emails are wanted. */
	public record Task(String name, String skill, boolean withCalendar) {
	}

	private static final String RUBRIC = "references/priority-rubric.md";

	private static final String FORMAT = "references/output-format.md";

	/** The most that the tools return. */
	private static final int MAX_RESULTS = 20;

	/** Meetings that need nothing from the user. */
	private static final Set<Kind> NOT_IN_BRIEF = EnumSet.of(Kind.ALREADY_THERE, Kind.OVER, Kind.NOT_POSSIBLE);

	private static final Set<Reason> LIMITS = EnumSet.of(Reason.OUT_OF_TIME, Reason.STEP_LIMIT, Reason.TOKEN_LIMIT,
			Reason.COST_LIMIT);

	private static final Executor THREADS = Thread::startVirtualThread;

	/** With the words that the user reads when the stage fails. */
	private enum Stage {

		READ("reading Gmail and Google Calendar"), FACTS("putting the facts in order"), RANK("ranking the emails"),
		WRITE("writing the text"), CHECK("checking the result");

		private final String description;

		Stage(String description) {
			this.description = description;
		}

	}

	private static final class StageFailed extends RuntimeException {

		private final Stage stage;

		private StageFailed(Stage stage) {
			super(stage.name(), null, false, false);
			this.stage = stage;
		}

	}

	private final EmailRanker ranker;

	private final BriefWriter writer;

	private final ToolExecutor tools;

	private final SkillService skills;

	private final KeptEmails kept;

	private final MeetingReader meetingReader;

	private final MeetingProposals proposals;

	private final GoogleConnectionService connections;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	private final Duration longestRead;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	BriefWorkflow(EmailRanker ranker, BriefWriter writer, ToolExecutor tools, SkillService skills, KeptEmails kept,
			MeetingReader meetingReader, MeetingProposals proposals, GoogleConnectionService connections, ModelCallRecorder recorder, AuditTrail audit, @Value("${app.mcp.timeout}") Duration longestRead,
			@Value("${app.time-zone}") String zone) {
		this.ranker = ranker;
		this.writer = writer;
		this.tools = tools;
		this.skills = skills;
		this.kept = kept;
		this.meetingReader = meetingReader;
		this.proposals = proposals;
		this.connections = connections;
		this.recorder = recorder;
		this.audit = audit;
		this.longestRead = longestRead;
		this.clock = UserClock.of(zone);
	}

	/**
	 * The run must still be open.
	 * @throws ModelException only when a limit of the run is reached
	 */
	public Outcome run(Run run, Task task, RunBudget budget) {
		try {
			return new Execution(run, task, budget).run();
		}
		catch (StageFailed ex) {
			return new Outcome(Status.FAILED, Outcome.STAGE_FAILED,
					"I could not finish this, because one step failed: " + ex.stage.description + ". Please try again.");
		}
	}

	/** The results of the first stage. {@code null} stands for a source that was not read. */
	private record Sources(FoundEntries emails, JsonNode emailContent, FoundEntries events, JsonNode eventContent,
			Set<SourceType> missing) {
	}

	/** {@code emails} have a ranking when a kept one is still valid. */
	private record Facts(List<Meeting> meetings, List<Mail> emails) {
	}

	/** One run through the stages. */
	private final class Execution {

		private final UUID runId;

		private final UUID userId;

		private final String request;

		private final Task task;

		private final RunBudget budget;

		private final ModelCallListener listener;

		private final Instant now;

		private final ZoneId zone = clock.getZone();

		private Execution(Run run, Task task, RunBudget budget) {
			this.runId = run.getId();
			this.userId = run.getUserId();
			this.request = run.getRequest();
			this.task = task;
			this.budget = budget;
			this.now = budget.now(clock).truncatedTo(ChronoUnit.SECONDS);
			this.listener = recorder.forRun(run.getId());
		}

		private Outcome run() {
			Sources sources = stage(Stage.READ, this::read, read -> Map.of("emails", size(read.emails()), "events",
					size(read.events()), "missing", read.missing().stream().map(Enum::name).sorted().toList()));
			if (sources.emails() == null && sources.events() == null) {
				return new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED, "Could not read "
						+ sources.missing().stream().sorted().map(SourceType::label).collect(Collectors.joining(" and "))
						+ ", so I have nothing to tell you. Please try again.");
			}
			SkillSession skill = skills.start(runId, listener);
			skill.selectForWorkflow(task.name(), task.skill());
			String procedure = skill.load().content();
			String rubric = skill.read(RUBRIC).orElseThrow().content();
			String format = skill.read(FORMAT).orElseThrow().content();
			// What is due today is not due today tomorrow, so a ranking counts for one day
			String version = ranker.version(rubric + now.atZone(zone).toLocalDate());

			Facts facts = stage(Stage.FACTS, () -> facts(sources, version), found -> Map.of("meetings",
					found.meetings().size(), "emails", found.emails().size(), "ranked_before", found.emails().size()
							- unranked(found.emails()).size()));
			List<Mail> emails = rank(facts, rubric, version);
			Written written = stage(Stage.WRITE, () -> write(facts, emails, procedure + "\n" + format, sources.missing()),
					text -> Map.of("emails", text.emails().size(), "actions", text.nextActions().size()));
			Outcome brief = stage(Stage.CHECK, () -> check(sources, facts, emails, written),
					outcome -> Map.of("sources", outcome.evidence().size()));
			return task.withCalendar() ? withEvents(brief, sources, emails, EventText.of(written.language())) : brief;
		}

		/** Looks for meetings after the brief is ready. A problem adds one line below it and changes nothing else. */
		private Outcome withEvents(Outcome brief, Sources sources, List<Mail> emails, EventText text) {
			// Nobody should be led to an event that a suspicious email wants
			List<Mail> read = emails.stream().filter(mail -> mail.opened() && !mail.ranking().suspicious()).toList();
			if (read.isEmpty()) {
				return brief;
			}
			long start = System.nanoTime();
			if (connections.findUsable(userId, GoogleConnectionService.CALENDAR_WRITE_SCOPE).isEmpty()) {
				event("SKIPPED", Outcome.CREATING_NOT_ALLOWED, 0, start);
				return below(brief, text, List.of(text.notAllowed()));
			}
			Proposals prepared;
			try {
				List<MeetingReader.Found> found = meetingReader
					.read(read.stream().map(Execution::source).toList(), Asked.NOTHING, now, zone, listener, budget)
					.orElse(null);
				if (found == null) {
					event("FAILED", "INVALID_OUTPUT", 0, start);
					return below(brief, text, List.of(text.failed()));
				}
				prepared = proposals.prepare(runId, userId, found, true, now, budget);
			}
			catch (ModelException ex) {
				event("FAILED", ex.getReason().name(), 0, start);
				return below(brief, text, List.of(text.failed()));
			}
			event("DONE", null, prepared.events().size(), start);
			return withEvents(brief, sources, prepared, text);
		}

		private void event(String outcome, String errorCode, int proposed, long start) {
			audit.stage(runId, "events", outcome, errorCode, Map.of("proposed", proposed), Duration.ofNanos(System.nanoTime() - start));
		}

		private Outcome withEvents(Outcome brief, Sources sources, Proposals prepared, EventText text) {
			List<Evidence> evidence = new ArrayList<>(brief.evidence());
			List<String> lines = new ArrayList<>();
			if (!prepared.events().isEmpty()) {
				lines.add(text.proposed(prepared.events().size()));
				// The card names its source emails
				prepared.events().forEach(event -> number(event.messageId(), sources, evidence));
			}
			for (Note note : prepared.notes()) {
				if (!NOT_IN_BRIEF.contains(note.kind())) {
					lines.add(text.line(note) + " [" + number(note.meeting().email().messageId(), sources, evidence) + "]");
				}
			}
			Outcome told = below(brief, text, lines);
			boolean card = !prepared.events().isEmpty();
			return new Outcome(card ? Status.WAITING_APPROVAL : told.status(), card ? Outcome.APPROVAL_REQUIRED : told.stopReason(),
					told.reply(), evidence, told.passages(),
					card ? new EventsDraft(true, brief.status() == Status.PARTIAL, prepared.events()) : null);
		}

		/** The number of this email among the sources. It gets a new one when the brief did not name it. */
		private int number(String messageId, Sources sources, List<Evidence> evidence) {
			for (Evidence source : evidence) {
				if (source.getSourceType() == SourceType.GMAIL && source.getProviderId().equals(messageId)) {
					return source.getKey().position();
				}
			}
			evidence.add(sources.emails().evidence(runId, evidence.size() + 1, "gmail:" + messageId));
			return evidence.size();
		}

		private static Outcome below(Outcome brief, EventText text, List<String> lines) {
			return lines.isEmpty() ? brief : new Outcome(brief.status(), brief.stopReason(), brief.reply() + "\n\n" + text.heading()
					+ lines.stream().map(line -> "\n- " + line).collect(Collectors.joining()), brief.evidence(), brief.passages());
		}

		private static Source source(Mail mail) {
			return new Source(mail.label(), mail.messageId(), mail.sender(), mail.subject(), instant(mail.date()), mail.shownText());
		}

		private <T> T stage(Stage stage, Supplier<T> work, Function<T, Map<String, Object>> counts) {
			long start = System.nanoTime();
			try {
				T result = work.get();
				record(stage, "DONE", null, counts.apply(result), start);
				return result;
			}
			catch (StageFailed ex) {
				record(stage, "FAILED", "INVALID_OUTPUT", Map.of(), start);
				throw ex;
			}
			catch (ModelException ex) {
				record(stage, "FAILED", ex.getReason().name(), Map.of(), start);
				if (LIMITS.contains(ex.getReason())) {
					throw ex;
				}
				throw new StageFailed(stage);
			}
		}

		private void record(Stage stage, String outcome, String errorCode, Map<String, Object> counts, long start) {
			audit.stage(runId, stage.name().toLowerCase(), outcome, errorCode, counts, Duration.ofNanos(System.nanoTime() - start));
		}

		private Sources read() {
			Period recent = BriefFacts.emails(now, zone);
			CompletableFuture<ToolResult> emails = call(ToolDefinitions.GMAIL_SEARCH,
					Map.of("from", iso(recent.from().toOffsetDateTime()), "max_results", MAX_RESULTS));
			CompletableFuture<ToolResult> events = null;
			if (task.withCalendar()) {
				Period day = BriefFacts.today(now, zone);
				events = call(ToolDefinitions.CALENDAR_LIST, Map.of("from", iso(day.from().toOffsetDateTime()), "to",
						iso(day.to().toOffsetDateTime()), "max_results", MAX_RESULTS));
			}
			Set<SourceType> missing = EnumSet.noneOf(SourceType.class);
			JsonNode emailContent = content(emails, SourceType.GMAIL, missing);
			JsonNode eventContent = (events != null) ? content(events, SourceType.CALENDAR, missing) : null;
			return new Sources(entries(emailContent), emailContent, entries(eventContent), eventContent, missing);
		}

		private CompletableFuture<ToolResult> call(String tool, Map<String, Object> arguments) {
			return CompletableFuture.supplyAsync(() -> budget.inBranch(() -> {
				if (!budget.hasTimeFor(longestRead)) {
					throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read");
				}
				return tools.call(runId, tool, arguments);
			}), THREADS);
		}

		private static JsonNode content(CompletableFuture<ToolResult> call, SourceType source, Set<SourceType> missing) {
			ToolResult result = await(call);
			if (result.error()) {
				missing.add(source);
				return null;
			}
			return result.content();
		}

		private FoundEntries entries(JsonNode content) {
			return (content != null) ? FoundEntries.of(content, zone) : null;
		}

		/** Opens every email whose text a later stage needs: those without a ranking and those that are shown. */
		private Facts facts(Sources sources, String version) {
			List<Meeting> meetings = (sources.eventContent() != null) ? BriefFacts.meetings(sources.eventContent(), now, zone)
					: List.of();
			if (sources.emailContent() == null) {
				return new Facts(meetings, List.of());
			}
			List<Mail> found = new ArrayList<>();
			for (JsonNode record : sources.emailContent().path("records")) {
				JsonNode details = record.path("metadata");
				found.add(new Mail("E" + (found.size() + 1), record.path("source_id").asString(), text(details, "sender"),
						text(details, "subject"), text(details, "date"), record.path("excerpt").asString(""), false, null));
			}
			Map<String, Ranking> rankings = kept.rankings(userId, found.stream().map(Mail::messageId).toList(), version);
			List<Mail> known = found.stream().map(mail -> mail.with(rankings.get(mail.messageId()))).toList();
			Map<String, CompletableFuture<ToolResult>> opened = new HashMap<>();
			for (Mail mail : known) {
				if (mail.ranking() == null || mail.ranking().priority() != Priority.LOW) {
					opened.put(mail.id(), call(ToolDefinitions.GMAIL_GET, Map.of("message_id", mail.messageId())));
				}
			}
			return new Facts(meetings, known.stream()
				.map(mail -> opened.containsKey(mail.id()) ? open(mail, await(opened.get(mail.id()))) : mail)
				.filter(Objects::nonNull)
				.toList());
		}

		/** Null when the email was deleted meanwhile. With another error its preview has to be enough. */
		private static Mail open(Mail mail, ToolResult result) {
			if (result.error()) {
				return result.errorCode().equals(Code.NOT_FOUND.name()) ? null : mail;
			}
			return new Mail(mail.label(), mail.id(), mail.sender(), mail.subject(), mail.date(),
					result.content().path("records").path(0).path("excerpt").asString(""), true, mail.ranking());
		}

		private List<Mail> rank(Facts facts, String rubric, String version) {
			List<Mail> unranked = unranked(facts.emails());
			if (unranked.isEmpty()) {
				record(Stage.RANK, "SKIPPED", null, Map.of(), System.nanoTime());
				return facts.emails();
			}
			Map<String, Ranking> rankings = stage(Stage.RANK, () -> {
				Map<String, String> context = Map.of("rubric", rubric, "now", UserClock.describe(now, zone), "meetings",
						task.withCalendar() ? BriefFacts.forModel(facts.meetings(), now.atZone(zone).toLocalDate()) : "not read",
						"request", request);
				Map<String, Ranking> given = ranker.rank(context, unranked, BriefFacts.forModel(unranked, zone), listener, budget)
					.orElseThrow(() -> new StageFailed(Stage.RANK));
				// A ranking of a preview is not kept, because the whole text can change it
				unranked.stream()
					.filter(Mail::opened)
					.forEach(mail -> kept.rank(userId, mail.messageId(), given.get(mail.label()), version));
				return given;
			}, given -> Map.of("emails", given.size()));
			return facts.emails()
				.stream()
				.map(mail -> (mail.ranking() != null) ? mail : mail.with(rankings.get(mail.label())))
				.toList();
		}

		private Written write(Facts facts, List<Mail> emails, String procedure, Set<SourceType> missing) {
			List<Mail> shown = BriefText.shown(emails);
			Map<String, String> values = Map.of("procedure", procedure, "now", UserClock.describe(now, zone), "parts",
					task.withCalendar() ? "whole brief" : "emails only", "missing_sources",
					missing.isEmpty() ? "none" : missing.stream().map(SourceType::label).collect(Collectors.joining(", ")),
					"meetings", BriefFacts.forModel(facts.meetings(), now.atZone(zone).toLocalDate()), "emails",
					BriefFacts.forModel(shown, zone), "request", request);
			return writer.write(values, facts.meetings(), shown, task.withCalendar(), listener, budget)
				.orElseThrow(() -> new StageFailed(Stage.WRITE));
		}

		private Outcome check(Sources sources, Facts facts, List<Mail> emails, Written written) {
			BriefText text = new BriefText(new Content(task.withCalendar(), now.atZone(zone).toLocalDate(), facts.meetings(),
					sources.events() != null && sources.events().moreAvailable(), emails,
					sources.emails() != null && sources.emails().moreAvailable(), sources.missing(), written));
			List<String> ids = text.sources();
			List<Evidence> evidence = IntStream.range(0, ids.size())
				.mapToObj(i -> entriesOf(sources, ids.get(i)).evidence(runId, i + 1, ids.get(i)))
				.toList();
			// The words that the ranking of an email is based on
			List<EvidencePassage> passages = emails.stream()
				.filter(mail -> mail.opened() && mail.ranking().quoteStart() != null && ids.contains(mail.id()))
				.map(mail -> new EvidencePassage(runId, ids.indexOf(mail.id()) + 1, mail.ranking().quoteStart(),
						mail.ranking().quoteLength()))
				.toList();
			Set<SourceType> readable = EnumSet.noneOf(SourceType.class);
			if (sources.emails() != null) {
				readable.add(SourceType.GMAIL);
			}
			if (sources.events() != null) {
				readable.add(SourceType.CALENDAR);
			}
			Verdict verdict = CompletionCheck.decide(ids.isEmpty() ? Claim.NOT_FOUND : Claim.ANSWERED,
					new Found(task.withCalendar() ? 2 : 1, readable, sources.missing(), ids.size(), false));
			return new Outcome(verdict.status(), verdict.stopReason(), text.toString(), evidence, passages);
		}

	}

	private static FoundEntries entriesOf(Sources sources, String id) {
		return id.startsWith("gmail:") ? sources.emails() : sources.events();
	}

	private static List<Mail> unranked(List<Mail> emails) {
		return emails.stream().filter(mail -> mail.ranking() == null).toList();
	}

	private static int size(FoundEntries entries) {
		return (entries != null) ? entries.size() : 0;
	}

	private static String text(JsonNode details, String name) {
		return details.has(name) ? details.path(name).asString() : null;
	}

	private static Instant instant(String date) {
		try {
			return (date != null) ? OffsetDateTime.parse(date).toInstant() : null;
		}
		catch (DateTimeException ex) {
			return null;
		}
	}

	private static String iso(OffsetDateTime time) {
		return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(time);
	}

	private static ToolResult await(CompletableFuture<ToolResult> result) {
		try {
			return result.join();
		}
		catch (CompletionException ex) {
			if (ex.getCause() instanceof Error error) {
				throw error;
			}
			throw (ex.getCause() instanceof RuntimeException cause) ? cause : ex;
		}
	}

}
