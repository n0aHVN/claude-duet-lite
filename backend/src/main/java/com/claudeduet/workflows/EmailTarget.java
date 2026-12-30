package com.claudeduet.workflows;

import java.text.Normalizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.common.TitleWords;
import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.connectors.gmail.KeptEmails.Email;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.harness.Outcome;
import com.claudeduet.harness.SearchValues;
import com.claudeduet.harness.SearchValues.Search;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Finds and opens the one email that a request is about, or asks which one is meant. */
@Component
class EmailTarget {

	private static final int MOST_FOUND = 5;

	/** Words of a request that say what to do, and not which email is meant. */
	private static final Set<String> NOT_NAMING = Set.of("add", "put", "create", "make", "save", "set", "schedule", "please", "can",
			"could", "you", "to", "my", "me", "in", "into", "on", "at", "of", "it", "is", "one", "this", "that", "from", "email", "mail",
			"calendar", "thêm", "tạo", "đưa", "lưu", "vào", "lên", "cho", "tôi", "mình", "giúp", "trong", "từ", "đó", "này");

	/**
	 * The words of one workflow.
	 * @param search tells the model what to look for
	 * @param which the question when several emails fit
	 * @param nothingDone such as "I wrote no reply"
	 * @param byWords whether words of the request may select one of several emails. Not for a reply, because its text could
	 * match an email by chance and so select who receives it
	 */
	record Wording(String search, String which, String nothingDone, boolean byWords) {
	}

	/** Either an email to open, or how the run ends without one. */
	record Target(String messageId, Outcome end) {
	}

	/**
	 * Either the opened email, or how the run ends without it.
	 * @param email null when it was not kept
	 */
	record Opened(Email email, String text, List<Evidence> evidence, Outcome end) {
	}

	private final SearchValues values;

	private final ToolExecutor tools;

	private final KeptEmails kept;

	private final ModelCallRecorder recorder;

	private final Duration longestRead;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	EmailTarget(ModelClient model, ToolDefinitions definitions, ToolExecutor tools, KeptEmails kept,
			ModelCallRecorder recorder, @Value("${app.mcp.timeout}") Duration longestRead,
			@Value("${app.time-zone}") String zone) {
		this.clock = UserClock.of(zone);
		this.values = new SearchValues(model, definitions, clock);
		this.tools = tools;
		this.kept = kept;
		this.recorder = recorder;
		this.longestRead = longestRead;
	}

	ZoneId zone() {
		return clock.getZone();
	}

	Instant now(RunBudget budget) {
		return budget.now(clock).truncatedTo(ChronoUnit.SECONDS);
	}

	/**
	 * What the conversation names comes first, then the email of the waiting card, then a search.
	 * @param ofCard the email that a waiting card is about, or null
	 */
	Target find(Run run, ConversationContext before, List<KnownItem> named, String ofCard, Wording wording, RunBudget budget) {
		List<KnownItem> emails = emails(named);
		if (emails.isEmpty() && before.lastReply() != ConversationContext.LastReply.NONE) {
			if (ofCard != null) {
				return new Target(ofCard, null);
			}
			emails = emails(before.lastItems());
			if (wording.byWords() && before.lastReply() == ConversationContext.LastReply.ANSWER
					&& sharingMost(emails, run.getRequest()).isEmpty()) {
				// Such as "Add the Sigma meeting" after a reply about Omega. The answer to a question stays with its email
				List<KnownItem> earlier = sharingMost(emails(before.items()), run.getRequest());
				emails = earlier.isEmpty() ? emails : earlier;
			}
		}
		if (emails.size() > 1 && wording.byWords()) {
			List<KnownItem> described = sharingMost(emails, run.getRequest());
			emails = described.isEmpty() ? emails : described;
		}
		if (emails.size() == 1) {
			return new Target(emails.getFirst().evidence().getProviderId(), null);
		}
		return (emails.size() > 1) ? new Target(null, whichOne(run, emails.stream().map(KnownItem::evidence).toList(), wording))
				: search(run, before, wording, budget);
	}

	private static List<KnownItem> emails(List<KnownItem> items) {
		return items.stream().filter(item -> item.evidence().getSourceType() == SourceType.GMAIL).toList();
	}

	/** Those whose subject and sender share the most words with the request, such as "Omega". Empty when none shares one. */
	private static List<KnownItem> sharingMost(List<KnownItem> emails, String request) {
		Set<String> words = new HashSet<>(TitleWords.of(normal(request)));
		words.removeAll(NOT_NAMING);
		Map<KnownItem, Long> shared = new LinkedHashMap<>();
		emails.forEach(email -> shared.put(email, TitleWords.of(normal(names(email.evidence()))).stream().filter(words::contains).count()));
		long most = shared.values().stream().mapToLong(Long::longValue).max().orElse(0);
		return emails.stream().filter(email -> most > 0 && shared.get(email) == most).toList();
	}

	/** Without the address, because its parts such as "com" name nobody. */
	private static String names(Evidence email) {
		return Objects.toString(email.getSubject(), "") + " " + Objects.toString(email.getSender(), "").replaceAll("<[^>]*>", "");
	}

	/** Vietnamese letters can be written in two ways that look the same. */
	private static String normal(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFC);
	}

	private Target search(Run run, ConversationContext before, Wording wording, RunBudget budget) {
		Instant now = now(budget);
		Search search = values.propose(SourceType.GMAIL,
				values.context(SourceType.GMAIL, wording.search() + "\n" + run.getRequest(), before.messages(), now), now,
				recorder.forRun(run.getId()), budget);
		if (search == null) {
			return new Target(null, new Outcome(Status.FAILED, Outcome.INVALID_ARGUMENTS,
					"I could not work out which email you mean. Please name its sender or subject."));
		}
		ToolResult result = read(run.getId(), search.tool(), search.received(MOST_FOUND), budget);
		if (result.error()) {
			return new Target(null, notRead(result, wording));
		}
		FoundEntries found = FoundEntries.of(result.content(), clock.getZone());
		List<String> ids = List.copyOf(found.ids());
		if (ids.isEmpty()) {
			return new Target(null, new Outcome(Status.COMPLETED, Outcome.NOT_FOUND, "I found no matching email " + search.period()
					+ ", so " + wording.nothingDone() + ". Please name the sender, the subject or the day."));
		}
		if (ids.size() == 1) {
			return new Target(ids.getFirst().substring(ids.getFirst().indexOf(':') + 1), null);
		}
		return new Target(null,
				whichOne(run, ids.stream().map(id -> found.evidence(run.getId(), ids.indexOf(id) + 1, id)).toList(), wording));
	}

	/** The emails become sources of the question, so that "the first one" can be understood. */
	private Outcome whichOne(Run run, List<Evidence> emails, Wording wording) {
		List<Evidence> most = emails.subList(0, Math.min(MOST_FOUND, emails.size()));
		StringBuilder question = new StringBuilder(wording.which());
		most.forEach(email -> question.append("\n- ").append(FoundEntries.sourceLine(email, Instant.MIN, clock.getZone())));
		return new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, question.toString(),
				most.stream()
					.map(email -> Evidence.email(run.getId(), most.indexOf(email) + 1, email.getProviderId(), email.getRetrievedAt(),
							email.getSender(), email.getSubject(), email.getSentAt()))
					.toList());
	}

	Opened open(Run run, String messageId, Wording wording, RunBudget budget) {
		ToolResult opened = read(run.getId(), ToolDefinitions.GMAIL_GET, Map.of("message_id", messageId), budget);
		if (opened.error()) {
			return new Opened(null, null, List.of(), notRead(opened, wording));
		}
		FoundEntries entries = FoundEntries.of(opened.content(), clock.getZone());
		return new Opened(kept.find(run.getUserId(), List.of(messageId)).get(messageId),
				opened.content().path("records").path(0).path("excerpt").asString(""),
				List.of(entries.evidence(run.getId(), 1, entries.ids().iterator().next())), null);
	}

	private ToolResult read(UUID runId, String tool, Map<String, Object> arguments, RunBudget budget) {
		if (!budget.hasTimeFor(longestRead)) {
			throw new ModelException(Reason.OUT_OF_TIME, "There was not enough time left to read Gmail");
		}
		return tools.call(runId, tool, arguments);
	}

	private static Outcome notRead(ToolResult result, Wording wording) {
		return Code.NOT_FOUND.name().equals(result.errorCode())
				? new Outcome(Status.COMPLETED, Outcome.NOT_FOUND, "This email is no longer in Gmail, so " + wording.nothingDone() + ".")
				: new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED,
						result.content().path("message").asString() + ". " + wording.nothingDone() + ".");
	}

}
