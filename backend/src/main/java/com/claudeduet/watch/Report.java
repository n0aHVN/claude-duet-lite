package com.claudeduet.watch;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolPolicy.Caller;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassage;
import com.claudeduet.persistence.FoundEmail;
import com.claudeduet.persistence.FoundEmailRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.watch.WatchText.Line;
import com.claudeduet.watch.WatchText.Problem;

/** The emails of one message with their sources. Each is asked for in Gmail first, because it can be deleted by now. */
final class Report {

	/** Gmail could not be read, so the work ends here and everything stays as it is saved. */
	static final class GmailFailed extends RuntimeException {

		private final Problem problem;

		GmailFailed(String errorCode) {
			super(errorCode, null, false, false);
			this.problem = errorCode.equals(Code.PERMISSION_DENIED.name()) ? Problem.SIGN_IN : Problem.GMAIL;
		}

		Problem problem() {
			return problem;
		}

	}

	private final ToolExecutor tools;

	private final FoundEmailRepository found;

	private final Run run;

	private final Instant now;

	private final ZoneId zone;

	final List<Line> lines = new ArrayList<>();

	final List<Evidence> evidence = new ArrayList<>();

	final List<EvidencePassage> passages = new ArrayList<>();

	/** The entries of the list. */
	final List<UUID> emails = new ArrayList<>();

	Report(ToolExecutor tools, FoundEmailRepository found, Run run, Instant now, ZoneId zone) {
		this.tools = tools;
		this.found = found;
		this.run = run;
		this.now = now;
		this.zone = zone;
	}

	static ToolResult read(ToolExecutor tools, Run run, String messageId) {
		return tools.call(run.getId(), Caller.WATCH, ToolDefinitions.GMAIL_GET, Map.of("message_id", messageId), null);
	}

	/**
	 * {@code ranking} is null when there is none; otherwise its reason is the text of the line.
	 * @return the text of the email, or null when it is gone and was left out
	 * @throws GmailFailed when Gmail does not say whether it exists
	 */
	String add(FoundEmail email, Ranking ranking) {
		ToolResult result = read(tools, run, email.getGmailMessageId());
		if (result.error()) {
			if (!result.errorCode().equals(Code.NOT_FOUND.name())) {
				throw new GmailFailed(result.errorCode());
			}
			found.done(List.of(email.getId()), null, now);
			return null;
		}
		int number = lines.size() + 1;
		Evidence source = FoundEntries.of(result.content(), zone).evidence(run.getId(), number, "gmail:" + email.getGmailMessageId());
		evidence.add(source);
		if (ranking != null && ranking.quoteStart() != null) {
			passages.add(new EvidencePassage(run.getId(), number, ranking.quoteStart(), ranking.quoteLength()));
		}
		lines.add(new Line(source.getSender(), source.getSubject(), (ranking != null) ? ranking.reason() : null,
				ranking != null && ranking.suspicious(), number));
		emails.add(email.getId());
		return result.content().path("records").path(0).path("excerpt").asString("");
	}

}
