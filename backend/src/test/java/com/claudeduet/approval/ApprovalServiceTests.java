package com.claudeduet.approval;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.Conversation;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class ApprovalServiceTests extends IntegrationTest {

	@Autowired
	private ApprovalService approvals;

	@Autowired
	private EmailSender sender;

	@Autowired
	private RunRepository runs;

	@Autowired
	private ConversationRepository conversations;

	private UUID user;

	private UUID conversation;

	@BeforeEach
	void aConversation() {
		browser.signIn(FakeGoogle.ANNA);
		user = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
		conversation = conversations.save(new Conversation(user)).getId();
	}

	private Card card(UUID conversation, String text) {
		Run run = new Run(user, "Reply to Lan", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Please check it.");
		return approvals.save(runs.save(run), new Draft("m1", "t1", "lan@example.com", "Lan", "Re: Alpha", text));
	}

	private State state(Card card) {
		return approvals.find(user, card.id()).orElseThrow().state();
	}

	private String stopReason(Card card) {
		return runs.findById(card.runId()).orElseThrow().getStopReason();
	}

	private void over() {
		jdbc.update("UPDATE approval SET created_at = now() - interval '16 minutes', expires_at = now() - interval '1 minute'");
	}

	@Test
	void keepsACardWithAnEncryptedText() {
		Card saved = card(conversation, "wallaby");

		Card read = approvals.find(user, saved.id()).orElseThrow();
		assertThat(read.email()).isEqualTo(new Draft("m1", "t1", "lan@example.com", "Lan", "Re: Alpha", "wallaby"));
		assertThat(read.action()).isEqualTo(Action.SEND_REPLY);
		assertThat(read.decidedAt()).isNull();
		assertThat(Duration.between(Instant.now(), read.expiresAt())).isBetween(Duration.ofMinutes(14), Duration.ofMinutes(15));
		assertThat(approvals.waiting(conversation)).contains(read);
		assertThat(approvals.waiting(null)).isEmpty();
		assertThat(approvals.find(UUID.randomUUID(), saved.id())).isEmpty();
		assertThat(jdbc.queryForObject("SELECT encode(encrypted_text, 'escape') FROM outgoing_email", String.class))
			.doesNotContain("wallaby");
		assertThat(jdbc.queryForMap("SELECT type, name, decision, outcome, sanitized_args::text AS details FROM span"))
			.isEqualTo(Map.of("type", "APPROVAL", "name", "SEND_REPLY", "decision", "ASK", "outcome", "WAITING", "details",
					"{\"text_length\": 7}"));
	}

	@Test
	void aNewCardReplacesTheOneOfTheSameConversation() {
		Card old = card(conversation, "old");
		Card other = card(conversations.save(new Conversation(user)).getId(), "other");

		Card current = card(conversation, "new");

		assertThat(state(old)).isEqualTo(State.REPLACED);
		assertThat(stopReason(old)).isEqualTo("APPROVAL_REPLACED");
		assertThat(state(other)).isEqualTo(State.WAITING);
		assertThat(approvals.waiting(conversation).orElseThrow().id()).isEqualTo(current.id());
		assertNothingIsSentFor(old, State.REPLACED);
	}

	private void assertNothingIsSentFor(Card card, State end) {
		assertThat(sender.approve(user, card.id(), "yes", null).orElseThrow().state()).isEqualTo(end);
		assertThat(approvals.deny(user, card.id()).orElseThrow().state()).isEqualTo(end);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void aDeniedCardStaysDenied() {
		Card card = card(conversation, "text");

		Card denied = approvals.deny(user, card.id()).orElseThrow();

		assertThat(denied.state()).isEqualTo(State.DENIED);
		assertThat(denied.decidedAt()).isNotNull();
		assertThat(stopReason(card)).isEqualTo("APPROVAL_DENIED");
		assertNothingIsSentFor(card, State.DENIED);
		assertThat(jdbc.queryForList("SELECT outcome FROM span WHERE type = 'APPROVAL' ORDER BY created_at", String.class))
			.containsExactly("WAITING", "DENIED");
	}

	@Test
	void aCardOfAnotherUserCannotBeDenied() {
		Card card = card(conversation, "text");

		assertThat(approvals.deny(UUID.randomUUID(), card.id())).isEmpty();
		assertThat(state(card)).isEqualTo(State.WAITING);
	}

	@Test
	void whenTheTimeIsOverTheCardIsExpiredWhateverHappensNext() {
		Card read = card(conversation, "one");
		over();
		assertThat(approvals.waiting(conversation)).isEmpty();
		sender.settle(conversation);
		assertThat(state(read)).isEqualTo(State.EXPIRED);
		assertThat(stopReason(read)).isEqualTo("APPROVAL_EXPIRED");
		assertNothingIsSentFor(read, State.EXPIRED);

		Card approved = card(conversation, "two");
		over();
		assertThat(sender.approve(user, approved.id(), "two", null).orElseThrow().state()).isEqualTo(State.EXPIRED);

		Card denied = card(conversation, "three");
		over();
		assertThat(approvals.deny(user, denied.id()).orElseThrow().state()).isEqualTo(State.EXPIRED);

		Card replaced = card(conversation, "four");
		over();
		card(conversation, "five");
		assertThat(state(replaced)).isEqualTo(State.EXPIRED);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void ofApproveAndDenyAtTheSameTimeOneCounts() {
		google.addMessage("m1", "Lan <lan@example.com>", "Alpha", List.of("INBOX"), FakeGoogle.part("text/plain", "x"));
		Card card = card(conversation, "text");

		CompletableFuture.allOf(CompletableFuture.runAsync(() -> sender.approve(user, card.id(), "text", null)),
				CompletableFuture.runAsync(() -> approvals.deny(user, card.id())))
			.join();

		State end = state(card);
		assertThat(end).isIn(State.DENIED, State.FAILED);
		assertThat(jdbc.queryForObject("SELECT count(*) FROM span WHERE type = 'APPROVAL' AND outcome IN ('SENDING', 'DENIED')",
				Integer.class))
			.isEqualTo(1);
	}

	@Test
	void aChangedRowIsNotSent() {
		Card card = card(conversation, "text");
		jdbc.update("UPDATE outgoing_email SET recipient = 'eve@example.com'");

		sender.approve(user, card.id(), "text", null);

		assertThat(google.sent).isEmpty();
	}

	@Test
	void forgettingEndsWaitingCardsAndDeletesTheContent() {
		Card denied = card(conversation, "one");
		approvals.deny(user, denied.id());
		Card waiting = card(conversation, "two");

		approvals.forget(user);

		assertThat(state(denied)).isEqualTo(State.DENIED);
		assertThat(state(waiting)).isEqualTo(State.CANCELLED);
		assertThat(stopReason(waiting)).isEqualTo("APPROVAL_CANCELLED");
		assertThat(count("outgoing_email")).isZero();
		assertThat(approvals.find(user, waiting.id()).orElseThrow().email()).isNull();
		assertNothingIsSentFor(waiting, State.CANCELLED);
	}

	@Test
	void knowsAddressesThatNobodyReads() {
		for (String address : List.of("noreply@example.com", "no-reply-42@example.com", "do_not_reply@example.com")) {
			assertThat(new Card(null, null, Action.SEND_REPLY, State.WAITING, new Draft("m", "t", address, null, "s", "x"), null, null)
				.noReplyAddress()).as(address).isTrue();
		}
		assertThat(card(conversation, "x").noReplyAddress()).isFalse();
	}

}
