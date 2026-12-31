package com.claudeduet.watch;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.FoundEmail;
import com.claudeduet.persistence.FoundEmailRepository;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.watch.AppMessages.Kind;
import com.claudeduet.watch.AppMessages.Message;
import com.claudeduet.watch.Report.GmailFailed;
import com.claudeduet.watch.WatchText.Line;
import com.claudeduet.watch.WatchText.Problem;
import com.claudeduet.workflows.BriefFacts.Mail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** One message an hour about the new emails that are not urgent: normal ones, low ones, and those without a priority. */
@Component
public class HourlyUpdate {

	private static final int MOST = 100;

	/** So many emails get a text of the model. The others are listed with sender and subject. */
	private static final int WRITTEN = 20;

	private final AppMessages messages;

	private final EmailWatch watch;

	private final UpdateWriter writer;

	private final ToolExecutor tools;

	private final KeptEmails kept;

	private final FoundEmailRepository found;

	private final ModelCallRecorder recorder;

	private final RunBudgets budgets;

	private final ZoneId zone;

	HourlyUpdate(AppMessages messages, EmailWatch watch, UpdateWriter writer, ToolExecutor tools, KeptEmails kept,
			FoundEmailRepository found, ModelCallRecorder recorder, RunBudgets budgets, @Value("${app.time-zone}") String zone) {
		this.messages = messages;
		this.watch = watch;
		this.writer = writer;
		this.tools = tools;
		this.kept = kept;
		this.found = found;
		this.recorder = recorder;
		this.budgets = budgets;
		this.zone = UserClock.of(zone).getZone();
	}

	/**
	 * Does nothing when no email waits, or when this due time had its message already.
	 * @param due the minute at which it is due, in the user's time zone
	 * @param catchUpDue asked when no check is working: before a catch-up nobody knows which emails still count
	 */
	public void update(UUID userId, String due, Instant now, BooleanSupplier catchUpDue) {
		messages.alone(() -> {
			if (!catchUpDue.getAsBoolean()) {
				update(userId, due, now);
			}
			return null;
		});
	}

	private void update(UUID userId, String due, Instant now) {
		List<FoundEmail> open = found.findOf(userId, List.of(FoundEmail.Status.WAITING, FoundEmail.Status.FAILED));
		Map<String, Ranking> rankings = new HashMap<>(
				kept.rankings(userId, open.stream().map(FoundEmail::getGmailMessageId).toList()));
		// One that could not be ranked has no priority that counts
		open.stream().filter(email -> email.getStatus() == FoundEmail.Status.FAILED).forEach(email -> rankings.remove(email.getGmailMessageId()));
		List<FoundEmail> waiting = open.stream()
			.filter(email -> !email.isUrgentOnly() && belongsHere(email, rankings.get(email.getGmailMessageId())))
			.sorted(Comparator.comparing(email -> order(rankings.get(email.getGmailMessageId()))))
			.limit(MOST)
			.toList();
		if (waiting.isEmpty()) {
			return;
		}
		messages.startOnce(userId, Kind.UPDATE, due).ifPresent(run -> write(run, waiting, rankings, now));
	}

	/** An urgent one, and one that lost its priority, are left to the next check. */
	private static boolean belongsHere(FoundEmail email, Ranking ranking) {
		return email.getStatus() == FoundEmail.Status.FAILED || (ranking != null && ranking.priority() != Priority.HIGH);
	}

	private static int order(Ranking ranking) {
		return (ranking == null) ? 2 : (ranking.priority() == Priority.NORMAL) ? 0 : 1;
	}

	private void write(Run run, List<FoundEmail> waiting, Map<String, Ranking> rankings, Instant now) {
		WatchText text = messages.text(run.getUserId());
		Report report = new Report(tools, found, run, now, zone);
		List<Mail> forModel = new ArrayList<>();
		List<List<Line>> parts = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		List<Integer> partOf = new ArrayList<>();
		try {
			for (FoundEmail email : waiting) {
				Ranking ranking = rankings.get(email.getGmailMessageId());
				String content = report.add(email, ranking);
				if (content == null) {
					continue;
				}
				partOf.add(order(ranking));
				if (ranking != null && forModel.size() < WRITTEN) {
					Evidence source = report.evidence.getLast();
					forModel.add(new Mail("E" + report.lines.size(), source.getSourceId(), source.getSender(), source.getSubject(),
							(source.getSentAt() != null) ? source.getSentAt().atZone(zone).toOffsetDateTime().toString() : null, content,
							true, ranking));
				}
			}
		}
		catch (GmailFailed ex) {
			messages.end(run, Status.FAILED, "RETRIEVAL_FAILED");
			watch.report(run.getUserId(), ex.problem(), now);
			return;
		}
		watch.works(run.getUserId(), Problem.GMAIL, Problem.SIGN_IN);
		if (report.lines.isEmpty()) {
			messages.discard(run, 0);
			return;
		}
		Map<String, String> texts = forModel.isEmpty() ? Map.of() : ask(run, forModel, text, now);
		for (Line line : report.lines) {
			String written = (texts != null) ? texts.get("E" + line.source()) : null;
			parts.get(partOf.get(line.source() - 1))
				.add(new Line(line.sender(), line.subject(), written, line.suspicious(), line.source()));
		}
		boolean said = messages.say(run, new Message((texts != null) ? Status.COMPLETED : Status.PARTIAL, AppMessages.HOURLY_UPDATE,
				text.hourly(parts.get(0), parts.get(1), parts.get(2)), report.evidence, report.passages, report.emails, null));
		if (!said) {
			messages.discard(run, 0);
		}
	}

	/** Null when the model gave no text. The message is then only a list. */
	private Map<String, String> ask(Run run, List<Mail> emails, WatchText text, Instant now) {
		try {
			return writer.write(emails, text.language(), now, zone, recorder.forRun(run.getId()), budgets.start()).orElse(null);
		}
		catch (ModelException ex) {
			return null;
		}
	}

}
