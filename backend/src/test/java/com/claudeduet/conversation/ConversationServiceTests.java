package com.claudeduet.conversation;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import com.claudeduet.conversation.ConversationContext.LastReply;
import com.claudeduet.conversation.ConversationService.Loaded;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.Conversation;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/** Which messages and items a new message is understood with. Whole runs are in {@code ConversationTests}. */
class ConversationServiceTests extends IntegrationTest {

	private static final Instant START = Instant.parse("2026-12-25T01:00:00Z");

	@Autowired
	private ConversationService service;

	@Autowired
	private ResumeService resume;

	@Autowired
	private AppUserRepository users;

	@Autowired
	private ConversationRepository conversations;

	@Autowired
	private RunRepository runs;

	@Autowired
	private EvidenceRepository evidence;

	private UUID anna;

	private UUID conversation;

	private int messages;

	@BeforeEach
	void open() {
		anna = users.save(new AppUser("a", "anna@example.com")).getId();
		conversation = conversations.save(new Conversation(anna)).getId();
	}

	/** Each message is one minute later than the one before. */
	private UUID message(String request, Status status, String stopReason, String... emails) {
		Run run = new Run(anna, request, conversation, null);
		if (status != null) {
			run.end(status, stopReason, "reply to " + request);
		}
		UUID id = runs.save(run).getId();
		jdbc.update("UPDATE run SET started_at = ? WHERE id = ?",
				java.sql.Timestamp.from(START.plus(Duration.ofMinutes(messages++))), id);
		List<Evidence> named = new ArrayList<>();
		for (String email : emails) {
			named.add(Evidence.email(id, named.size() + 1, email, START, "Lan", "Subject " + email, START));
		}
		evidence.saveAll(named);
		return id;
	}

	private UUID answered(String request, String... emails) {
		return message(request, Status.COMPLETED, "ANSWERED", emails);
	}

	private UUID asked(String request) {
		return message(request, Status.COMPLETED, "CLARIFICATION_ASKED");
	}

	private List<String> requests() {
		return service.load(conversation, Instant.MAX).context().exchanges().stream().map(exchange -> exchange.request()).toList();
	}

	@Test
	void aNewConversationHasNothingBeforeIt() {
		for (UUID id : new UUID[] { null, conversation }) {
			Loaded loaded = service.load(id, Instant.MAX);

			assertThat(loaded.context()).isEqualTo(ConversationContext.NEW);
			assertThat(loaded.previousRunId()).isNull();
		}
	}

	@Test
	void keepsTheLastFiveExchangesFromOldestToNewest() {
		IntStream.range(0, 7).forEach(i -> answered("m" + i));

		assertThat(requests()).containsExactly("m2", "m3", "m4", "m5", "m6");
		assertThat(service.load(conversation, Instant.MAX).context().lastReply()).isEqualTo(LastReply.ANSWER);
	}

	@Test
	void theFirstRequestStaysWhileTheAppKeepsAsking() {
		answered("other");
		IntStream.range(0, 7).forEach(i -> asked("q" + i));

		assertThat(requests()).containsExactly("q0", "q3", "q4", "q5", "q6");
		assertThat(service.load(conversation, Instant.MAX).context().lastReply()).isEqualTo(LastReply.QUESTION);
	}

	@Test
	void anErrorDoesNotCloseTheQuestionButAnAnswerDoes() {
		asked("question");
		message("email", Status.FAILED, "MODEL_FAILED");
		assertThat(service.load(conversation, Instant.MAX).context().lastReply()).isEqualTo(LastReply.QUESTION);

		answered("email again");
		assertThat(service.load(conversation, Instant.MAX).context().lastReply()).isEqualTo(LastReply.ANSWER);
	}

	@Test
	void anAppMessageIsNoPartOfWhatTheUserTalksAbout() {
		UUID question = asked("question");
		Run urgent = Run.ofWatch(anna, "email-check:1");
		urgent.intoConversation(conversation);
		urgent.end(Status.COMPLETED, "URGENT_EMAIL", "Urgent: 1 new email needs you.");
		UUID app = runs.save(urgent).getId();

		Loaded loaded = service.load(conversation, Instant.MAX);
		assertThat(requests()).containsExactly("question");
		assertThat(loaded.context().lastReply()).isEqualTo(LastReply.QUESTION);
		assertThat(loaded.previousRunId()).isEqualTo(question);
		assertThat(runs.findTop50ByConversationIdAndRequestIsNotNullOrderByStartedAtDesc(conversation)).as("typed addresses").hasSize(1);
		assertThat(service.latest(anna).orElseThrow().messages()).extracting(result -> result.run().getId())
			.containsExactly(question, app);
	}

	@Test
	void aRunOfTheWatchCannotBeContinued() {
		Run check = runs.save(Run.ofWatch(anna, "email-check:1"));

		assertThat(resume.resume(anna, check.getId())).isEmpty();
		assertThat(resume.continuable(List.of(check))).isEmpty();
	}

	@Test
	void leavesOutAMessageWithoutAReply() {
		UUID ended = answered("ended");
		message("interrupted", null, null);

		assertThat(requests()).containsExactly("ended");
		assertThat(service.load(conversation, Instant.MAX).previousRunId()).isEqualTo(ended);
	}

	@Test
	void labelsTheItemsInTheOrderOfEachReplyAndEachItemOnce() {
		answered("two", "b", "a");
		answered("one", "a");
		answered("three", "c");

		ConversationContext context = service.load(conversation, Instant.MAX).context();

		assertThat(context.items()).extracting(KnownItem::label).containsExactly("S1", "S2", "S3");
		assertThat(context.items()).extracting(item -> item.evidence().getProviderId()).containsExactly("b", "a", "c");
		assertThat(context.exchanges().get(1).items()).extracting(KnownItem::label).containsExactly("S2");
		assertThat(context.find(List.of("S3", "S9"))).extracting(KnownItem::label).containsExactly("S3");
	}

	@Test
	void keepsTheNewestThirtyItems() {
		answered("old", IntStream.range(0, 20).mapToObj(i -> "old" + i).toArray(String[]::new));
		answered("new", IntStream.range(0, 20).mapToObj(i -> "new" + i).toArray(String[]::new));

		List<KnownItem> items = service.load(conversation, Instant.MAX).context().items();

		assertThat(items).hasSize(30);
		assertThat(items).filteredOn(item -> item.evidence().getProviderId().startsWith("new")).hasSize(20);
	}

	@Test
	void refusesTheConversationOfAnotherUserAndSavesNothing() {
		UUID ben = users.save(new AppUser("b", "ben@example.com")).getId();

		assertThatExceptionOfType(InvalidConversationException.class)
			.isThrownBy(() -> service.send(ben, "Who sent it?", conversation));
		assertThatExceptionOfType(InvalidConversationException.class)
			.isThrownBy(() -> service.send(anna, "Who sent it?", UUID.randomUUID()));
		assertThat(count("run")).isZero();
		assertThat(model.requests).isEmpty();
	}

	@Test
	void showsNoContentInLogs() {
		answered("secret", "m1");

		ConversationContext context = service.load(conversation, Instant.MAX).context();

		assertThat(context.toString() + context.items()).doesNotContain("secret", "Lan", "Subject");
	}

}
