package com.claudeduet.approval;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.Conversation;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.FakeGoogle.Failure;
import com.claudeduet.support.FakeGoogle.Sending;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

@ExtendWith(OutputCaptureExtension.class)
class EmailSenderTests extends IntegrationTest {

	private static final String TEXT = "I can join, wallaby.";

	@Autowired
	private EmailSender sender;

	@Autowired
	private ApprovalService approvals;

	@Autowired
	private ToolExecutor tools;

	@Autowired
	private RunRepository runs;

	@Autowired
	private ConversationRepository conversations;

	private UUID user;

	private UUID conversation;

	private Run run;

	private Card card;

	@BeforeEach
	void aCardWaits() {
		browser.signIn(FakeGoogle.ANNA);
		user = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
		google.addMessage("m1", "Lan <lan@example.com>", "Alpha", List.of("INBOX"), FakeGoogle.part("text/plain", "New time"));
		conversation = conversations.save(new Conversation(user)).getId();
		run = new Run(user, "Reply to Lan", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Please check it.");
		run = runs.save(run);
		card = approvals.save(run, new Draft("m1", "thread-m1", "lan@example.com", "Lan", "Re: Alpha", TEXT));
	}

	private Card approve() {
		return sender.approve(user, card.id(), TEXT, null).orElseThrow();
	}

	private State state() {
		return approvals.find(user, card.id()).orElseThrow().state();
	}

	private Run ended() {
		return runs.findById(run.getId()).orElseThrow();
	}

	/** Approved by a process that is gone. */
	private void interrupted(boolean requestWasMade) {
		assertThat(approvals.approve(card, card.email().subject(), TEXT)).isTrue();
		if (requestWasMade) {
			google.sending = Sending.ANSWER_LOST;
			tools.callApproved(run.getId(), "gmail_send_reply",
					Map.of("message_id", "m1", "thread_id", "thread-m1", "to", "lan@example.com", "subject", "Re: Alpha",
							"text", TEXT, "approval_id", card.id().toString()));
		}
		jdbc.update("UPDATE approval SET created_at = now() - interval '5 minutes', decided_at = now() - interval '61 seconds'");
	}

	@Test
	void sendsTheApprovedTextOnce(CapturedOutput output) {
		assertThat(approve().state()).isEqualTo(State.SENT);

		assertThat(google.sent).hasSize(1);
		assertThat(google.sent.values().iterator().next()).contains("To: lan@example.com\r\n", "Subject: Re: Alpha\r\n",
				"X-Claude-Duet-Approval: " + card.id());
		assertThat(google.sentThreads).containsExactly("thread-m1");
		assertThat(ended().getStatus()).isEqualTo(Status.COMPLETED);
		assertThat(ended().getStopReason()).isEqualTo("EMAIL_SENT");
		assertThat(jdbc.queryForMap("SELECT step_key, status, result->>'id' AS id FROM run_step"))
			.isEqualTo(Map.of("step_key", "send-email", "status", "DONE", "id", "sent1"));
		assertThat(jdbc.queryForObject("SELECT gmail_message_id FROM outgoing_email", String.class)).isEqualTo("sent1");
		assertThat(jdbc.queryForList("SELECT name || coalesce(sanitized_args::text, '') FROM span", String.class).toString()
				+ output.getAll()).doesNotContain("wallaby", "lan@example.com");
	}

	@Test
	void sendsTheEditedText() {
		sender.approve(user, card.id(), "Tôi đến lúc 22:15.", null);

		assertThat(google.sent.values().iterator().next())
			.contains(Base64.getMimeEncoder().encodeToString("Tôi đến lúc 22:15.".getBytes(StandardCharsets.UTF_8)));
		assertThat(approvals.find(user, card.id()).orElseThrow().email().text()).isEqualTo("Tôi đến lúc 22:15.");
		assertThat(jdbc.queryForObject("SELECT sanitized_args->>'edited' FROM span WHERE outcome = 'SENDING'", String.class))
			.isEqualTo("true");
	}

	@Test
	void aSecondPressSendsNothing() {
		approve();

		assertThat(approve().state()).isEqualTo(State.SENT);
		assertThat(google.sendRequests.get()).isEqualTo(1);
	}

	@Test
	void ofTwoPressesWithDifferentTextsOneIsSent() {
		CountDownLatch start = new CountDownLatch(1);
		List<CompletableFuture<Void>> presses = List.of("first", "second").stream().map(text -> CompletableFuture.runAsync(() -> {
			try {
				start.await();
			}
			catch (InterruptedException ex) {
				throw new IllegalStateException(ex);
			}
			sender.approve(user, card.id(), text, null);
		}, Thread::startVirtualThread)).toList();
		start.countDown();
		presses.forEach(CompletableFuture::join);

		assertThat(google.sendRequests.get()).isEqualTo(1);
		String kept = approvals.find(user, card.id()).orElseThrow().email().text();
		assertThat(google.sent.values().iterator().next()).contains(Base64.getEncoder().encodeToString(kept.getBytes()));
	}

	@Test
	void theCheckOfACardThatIsBeingSentWaits() {
		google.duringSend = () -> {
			jdbc.update("UPDATE approval SET created_at = now() - interval '5 minutes', decided_at = now() - interval '2 minutes'");
			sender.settle(conversation);
			assertThat(state()).isEqualTo(State.SENDING);
		};

		assertThat(approve().state()).isEqualTo(State.SENT);
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", " \n ", "a\0b" })
	void contentThatCannotBeSentKeepsTheCardOpen(String text) {
		assertThatExceptionOfType(InvalidContentException.class).isThrownBy(() -> sender.approve(user, card.id(), text, null))
			.withMessage("INVALID_TEXT");
		assertThatExceptionOfType(InvalidContentException.class)
			.isThrownBy(() -> sender.approve(user, card.id(), "x".repeat(2001), null));
		assertThatExceptionOfType(InvalidContentException.class)
			.isThrownBy(() -> sender.approve(user, card.id(), TEXT, "Another subject"))
			.withMessage("INVALID_SUBJECT");
		assertThat(state()).isEqualTo(State.WAITING);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void whenTheAnsweredEmailIsGoneNothingIsSent() {
		google.messages.clear();

		assertThat(approve().state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).isZero();
		assertThat(ended().getStopReason()).isEqualTo("EMAIL_NOT_SENT");
	}

	@Test
	void whenTheAnsweredEmailHasAnotherSenderNothingIsSent() {
		google.addMessage("m1", "Eve <eve@example.com>", "Alpha", List.of("INBOX"), FakeGoogle.part("text/plain", "x"));

		assertThat(approve().state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void withoutThePermissionNothingIsSent() {
		jdbc.update("UPDATE oauth_credential SET granted_scopes = replace(granted_scopes, ?, '')", FakeGoogle.GMAIL_SEND);

		assertThat(approve().state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void changedContentIsNotSent() {
		assertThat(approvals.approve(card, "Re: Alpha", TEXT)).isTrue();
		Map<String, Object> approved = Map.of("message_id", "m1", "thread_id", "thread-m1", "to",
				"lan@example.com", "subject", "Re: Alpha", "text", TEXT, "approval_id", card.id().toString());

		for (String part : List.of("to", "subject", "text", "message_id")) {
			Map<String, Object> changed = new HashMap<>(approved);
			changed.put(part, part.equals("to") ? "eve@example.com" : "other");
			assertThat(tools.callApproved(run.getId(), "gmail_send_reply", changed).errorCode()).isEqualTo("PERMISSION_DENIED");
		}
		jdbc.update("UPDATE approval SET created_at = now() - interval '5 minutes', decided_at = now() - interval '61 seconds'");
		assertThat(tools.callApproved(run.getId(), "gmail_send_reply", approved).errorCode()).as("too old")
			.isEqualTo("PERMISSION_DENIED");
		assertThat(google.sendRequests.get()).isZero();
		assertThat(count("run_step")).isZero();
	}

	@Test
	void theKeyInTheDatabaseStopsASecondSending() {
		jdbc.update("INSERT INTO run_step (run_id, step_key, kind, status, created_at) VALUES (?, 'send-email', 'CHANGE', 'STARTED', now())",
				run.getId());

		assertThat(approve().state()).isEqualTo(State.UNKNOWN);
		assertThat(google.sendRequests.get()).isZero();
	}

	@ParameterizedTest
	@ValueSource(ints = { 400, 403, 429 })
	void aRefusalOfGmailMeansNotSent(int status) {
		google.sendFailure = new Failure(status, "", null);

		assertThat(approve().state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).as("never tried again").isEqualTo(1);
	}

	@Test
	void aLostAnswerIsClearedUpByTheMark() {
		google.sending = Sending.ANSWER_LOST;

		assertThat(approve().state()).isEqualTo(State.SENT);
		assertThat(google.sendRequests.get()).isEqualTo(1);
	}

	@Test
	void withoutTheMarkTheResultIsNotKnown() {
		google.sending = Sending.REQUEST_LOST;

		assertThat(approve().state()).isEqualTo(State.UNKNOWN);
		assertThat(ended().getStatus()).isEqualTo(Status.PARTIAL);
		assertThat(ended().getReply()).contains("Sent folder");
		assertThat(approve().state()).isEqualTo(State.UNKNOWN);
		assertThat(google.sendRequests.get()).as("never tried again").isEqualTo(1);
	}

	@Test
	void aServerErrorIsNotTriedAgain() {
		google.sendFailure = new Failure(503, "", null);

		assertThat(approve().state()).isEqualTo(State.UNKNOWN);
		assertThat(google.sendRequests.get()).isEqualTo(1);
	}

	@Test
	void afterAStopBeforeTheRequestTheCardSaysNotSent() {
		interrupted(false);

		sender.settle(conversation);

		assertThat(state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void afterAStopBehindTheRequestTheEmailIsFound() {
		interrupted(true);

		sender.settle(conversation);

		assertThat(state()).isEqualTo(State.SENT);
		assertThat(google.sendRequests.get()).isEqualTo(1);
	}

	@Test
	void afterAStopWithoutAnswerOfGmailTheResultIsNotKnown() {
		interrupted(true);
		jdbc.update("UPDATE oauth_credential SET granted_scopes = replace(granted_scopes, ?, '')", FakeGoogle.GMAIL);

		sender.settle(conversation);

		assertThat(state()).isEqualTo(State.UNKNOWN);
	}

	@Test
	void aSendingThatCanStillRunIsNotJudged() {
		assertThat(approvals.approve(card, "Re: Alpha", TEXT)).isTrue();

		sender.settle(conversation);

		assertThat(state()).isEqualTo(State.SENDING);
	}

	/** A card for a new email, in a conversation where the user typed {@code request}. */
	private void aNewEmailWaits(String request, String recipient) {
		run = new Run(user, request, conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "A card for eve@example.com");
		run = runs.save(run);
		card = approvals.save(run, new Draft(null, null, recipient, null, "Late", TEXT));
	}

	@Test
	void sendsANewEmailWithTheShownSubjectOnce() {
		aNewEmailWaits("Write to minh@example.com that I can join", "minh@example.com");

		assertThat(sender.approve(user, card.id(), TEXT, "Tôi đến").orElseThrow().state()).isEqualTo(State.SENT);
		assertThat(sender.approve(user, card.id(), TEXT, "Again").orElseThrow().email().subject()).isEqualTo("Tôi đến");

		assertThat(google.sendRequests.get()).isEqualTo(1);
		assertThat(google.sent.values().iterator().next())
			.contains("To: minh@example.com\r\n", "X-Claude-Duet-Approval: " + card.id(),
					Base64.getEncoder().encodeToString("Tôi đến".getBytes(StandardCharsets.UTF_8)))
			.doesNotContain("In-Reply-To", "References");
		assertThat(google.reads).as("no email is read").isEmpty();
		assertThat(ended().getReply()).isEqualTo("I sent the email to minh@example.com.");
	}

	@Test
	void anAddressThatTheUserDidNotTypeGetsNothing() {
		aNewEmailWaits("Write to Eve that I can join", "eve@example.com");

		assertThat(sender.approve(user, card.id(), TEXT, "Late").orElseThrow().state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void aLostAnswerForANewEmailIsClearedUpByTheMark() {
		aNewEmailWaits("Write to minh@example.com", "minh@example.com");
		google.sending = Sending.ANSWER_LOST;

		assertThat(sender.approve(user, card.id(), TEXT, "Late").orElseThrow().state()).isEqualTo(State.SENT);
		assertThat(google.sendRequests.get()).isEqualTo(1);
	}

	@Test
	void anInterruptedNewEmailIsNotSentAgain() {
		aNewEmailWaits("Write to minh@example.com", "minh@example.com");
		assertThat(approvals.approve(card, "Late", TEXT)).isTrue();
		jdbc.update("UPDATE approval SET created_at = now() - interval '5 minutes', decided_at = now() - interval '61 seconds'");

		sender.settle(conversation);

		assertThat(state()).isEqualTo(State.FAILED);
		assertThat(google.sendRequests.get()).isZero();
	}

	@Test
	void aCardOfAnotherUserDoesNotExist() {
		assertThat(sender.approve(UUID.randomUUID(), card.id(), TEXT, null)).isEmpty();
		assertThat(state()).isEqualTo(State.WAITING);
	}

}
