package com.claudeduet.workflows;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Function;

import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.skills.SkillSession;
import com.claudeduet.workflows.BriefFacts.Mail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Gives emails their priority: takes the kept ones, opens the others, lets the model rank them, and keeps the result. */
@Component
public class EmailPriorities {

	private static final String RUBRIC = "references/priority-rubric.md";

	/** What a priority is based on. Priorities with another version are not used. */
	public record Rules(String rubric, String version) {
	}

	private final EmailRanker ranker;

	private final KeptEmails kept;

	EmailPriorities(EmailRanker ranker, KeptEmails kept) {
		this.ranker = ranker;
		this.kept = kept;
	}

	/**
	 * The Skill must be loaded. The rules count for one day, because what is due today is not due today tomorrow.
	 */
	public Rules rules(SkillSession skill, LocalDate day) {
		String rubric = skill.read(RUBRIC).orElseThrow().content();
		return new Rules(rubric, ranker.version(rubric + day));
	}

	/**
	 * Adds the kept priorities and opens every email whose text is needed: those without a priority and those that are not
	 * low. An email that was deleted meanwhile is left out. One that could not be opened keeps its preview and says so.
	 * {@code opener} starts reading the email with this Gmail ID.
	 */
	public List<Mail> open(UUID userId, List<Mail> found, Rules rules, Function<String, CompletableFuture<ToolResult>> opener) {
		Map<String, Ranking> rankings = kept.rankings(userId, found.stream().map(Mail::messageId).toList(), rules.version());
		List<Mail> known = found.stream().map(mail -> mail.with(rankings.get(mail.messageId()))).toList();
		Map<String, CompletableFuture<ToolResult>> opened = new HashMap<>();
		for (Mail mail : known) {
			if (mail.ranking() == null || mail.ranking().priority() != Priority.LOW) {
				opened.put(mail.id(), opener.apply(mail.messageId()));
			}
		}
		return known.stream()
			.map(mail -> opened.containsKey(mail.id()) ? opened(mail, await(opened.get(mail.id()))) : mail)
			.filter(Objects::nonNull)
			.toList();
	}

	/** Null when the email was deleted meanwhile. */
	private static Mail opened(Mail mail, ToolResult result) {
		if (result.error()) {
			return result.errorCode().equals(Code.NOT_FOUND.name()) ? null : mail;
		}
		JsonNode record = result.content().path("records").path(0);
		JsonNode details = record.path("metadata");
		return new Mail(mail.label(), mail.id(), known(mail.sender(), details, "sender"), known(mail.subject(), details, "subject"),
				known(mail.date(), details, "date"), record.path("excerpt").asString(""), true, mail.ranking());
	}

	private static String known(String value, JsonNode details, String name) {
		return (value != null || !details.has(name)) ? value : details.path(name).asString();
	}

	/**
	 * Asks the model once about all emails without a priority; there must be at least one. {@code context} holds now,
	 * meetings and request. Empty when the model twice gave no valid ranking.
	 */
	public Optional<List<Mail>> rank(UUID userId, List<Mail> emails, Rules rules, Map<String, String> context, ZoneId zone,
			ModelCallListener listener, RunBudget budget) {
		List<Mail> unranked = unranked(emails);
		Map<String, String> values = new HashMap<>(context);
		values.put("rubric", rules.rubric());
		return ranker.rank(values, unranked, BriefFacts.forModel(unranked, zone), listener, budget).map(given -> {
			// A priority from a preview is not kept, because the whole text can change it
			unranked.stream()
				.filter(Mail::opened)
				.forEach(mail -> kept.rank(userId, mail.messageId(), given.get(mail.label()), rules.version()));
			return emails.stream().map(mail -> (mail.ranking() != null) ? mail : mail.with(given.get(mail.label()))).toList();
		});
	}

	public static List<Mail> unranked(List<Mail> emails) {
		return emails.stream().filter(mail -> mail.ranking() == null).toList();
	}

	/** The result, or the error of the call itself. */
	static ToolResult await(CompletableFuture<ToolResult> result) {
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
