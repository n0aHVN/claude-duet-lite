package com.claudeduet.approval;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.claudeduet.approval.ApprovalService.Waiting;
import com.claudeduet.persistence.Approval.Action;
import com.claudeduet.persistence.Approval.State;
import com.claudeduet.persistence.CalendarChange;
import com.claudeduet.persistence.Conversation;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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

	private static EventsDraft.Event event(String title) {
		LocalDateTime start = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.MINUTES);
		return new EventsDraft.Event("m1", new EventValues(title, start, start.plusHours(1), "Asia/Ho_Chi_Minh", "Room 3",
				"From an email.", true, List.of()));
	}

	private Card events(boolean fromBrief, boolean sourceMissing) {
		Run run = new Run(user, "Brief", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Your brief.");
		return approvals.save(runs.save(run), new EventsDraft(fromBrief, sourceMissing, List.of(event("Alpha wallaby"), event("Beta"))));
	}

	private Run run(Card card) {
		return runs.findById(card.runId()).orElseThrow();
	}

	@Test
	void keepsEventsEncryptedAndDeletesThemOnDisconnect() {
		Card saved = events(true, false);

		Card read = approvals.find(user, saved.id()).orElseThrow();
		assertThat(read.events()).isEqualTo(saved.events());
		assertThat(read.hasEvents()).isTrue();
		assertThat(read.events()).extracting(event -> event.values().title()).containsExactly("Alpha wallaby", "Beta");
		assertThat(jdbc.queryForList("SELECT encode(encrypted_values, 'escape') FROM calendar_change", String.class).toString())
			.doesNotContain("wallaby");
		assertThat(jdbc.queryForList("SELECT sanitized_args::text FROM span", String.class)).containsExactly("{\"proposed\": 2}");

		approvals.forget(user);
		assertThat(count("calendar_change")).isZero();
		assertThat(state(saved)).isEqualTo(State.CANCELLED);
		assertThat(run(saved).getReply()).startsWith("Your brief.\n\nGoogle was disconnected");
	}

	@Test
	void eachKindOfCardReplacesOnlyItsOwn() {
		Card email = card(conversation, "text");
		Card brief = events(true, false);
		Card request = events(false, false);
		assertThat(state(email)).isEqualTo(State.WAITING);
		assertThat(state(brief)).isEqualTo(State.WAITING);
		assertThat(approvals.waiting(conversation).orElseThrow().id()).isEqualTo(email.id());
		assertThat(approvals.waitingKinds(conversation)).containsExactlyInAnyOrder(Waiting.REPLY, Waiting.EVENTS_FROM_EMAILS);

		Card newBrief = events(true, false);
		assertThat(state(brief)).isEqualTo(State.REPLACED);
		assertThat(state(request)).isEqualTo(State.WAITING);
		assertThat(state(email)).isEqualTo(State.WAITING);

		card(conversation, "new");
		assertThat(state(email)).isEqualTo(State.REPLACED);
		assertThat(state(newBrief)).isEqualTo(State.WAITING);
		assertThat(state(request)).isEqualTo(State.WAITING);
	}

	private Card own(UUID replaces, String... titles) {
		Run run = new Run(user, "Add them", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Please check it.");
		return approvals.save(runs.save(run), new EventsDraft(false, false, replaces,
				Stream.of(titles).map(title -> new EventsDraft.Event(null, event(title).values())).toList()));
	}

	@Test
	void aCorrectedCardReplacesOnlyTheOneThatItNames() {
		Card fromEmail = events(false, false);
		Card lunch = own(null, "Lunch");
		Card dinner = own(null, "Dinner");
		assertThat(approvals.waitingKinds(conversation)).containsExactlyInAnyOrder(Waiting.EVENTS_FROM_EMAILS, Waiting.OWN_EVENTS);
		assertThat(approvals.waitingOwnEvents(conversation)).extracting(Card::id).containsExactly(lunch.id(), dinner.id());
		assertThat(approvals.waitingEvents(conversation)).extracting(event -> event.values().title())
			.containsExactly("Alpha wallaby", "Beta");

		Card corrected = own(lunch.id(), "Late lunch");

		assertThat(corrected.replaces()).isEqualTo(lunch.id());
		assertThat(state(lunch)).isEqualTo(State.REPLACED);
		assertThat(run(lunch).getReply()).startsWith("A corrected card took the place");
		assertThat(List.of(state(fromEmail), state(dinner), state(corrected))).containsOnly(State.WAITING);
		assertThat(approvals.approve(lunch, Map.of(1, lunch.events().getFirst().values()))).isFalse();
	}

	@Test
	void aCardThatWasApprovedInTheMeantimeStaysAsItIs() {
		Card lunch = own(null, "Lunch");
		assertThat(approvals.approve(lunch, Map.of(1, lunch.events().getFirst().values()))).isTrue();

		own(lunch.id(), "Late lunch");

		assertThat(state(lunch)).isEqualTo(State.SENDING);
	}

	@ParameterizedTest
	@CsvSource(nullValues = "-", value = { "DONE, -, DONE, -, false, COMPLETED, CALENDAR_CHANGED, SENT",
			"DONE, -, NOT_DONE, REFUSED, false, PARTIAL, CALENDAR_PARTLY_CHANGED, SENT",
			"NOT_DONE, ALREADY_THERE, NOT_DONE, REFUSED, false, FAILED, CALENDAR_NOT_CHANGED, FAILED",
			"DONE, -, UNKNOWN, -, false, PARTIAL, CALENDAR_UNKNOWN, UNKNOWN",
			"DONE, -, DONE, -, true, PARTIAL, CALENDAR_CHANGED, SENT" })
	void theResultOfEachEventMakesTheEndOfTheRun(CalendarChange.State one, CalendarChange.Reason why, CalendarChange.State two,
			CalendarChange.Reason whyNot, boolean sourceMissing, Status expected, String stopReason, State state) {
		for (boolean fromBrief : sourceMissing ? new boolean[] { true } : new boolean[] { true, false }) {
			Card card = events(fromBrief, sourceMissing);
			assertThat(approvals.approve(card, Map.of(1, card.events().get(0).values(), 2, card.events().get(1).values()))).isTrue();
			approvals.started(card.id(), 1);
			approvals.ended(card.id(), 1, one, why);
			approvals.ended(card.id(), 2, two, whyNot);
			approvals.ended(card.id());

			assertThat(state(card)).isEqualTo(state);
			assertThat(run(card).getStopReason()).isEqualTo(stopReason);
			assertThat(run(card).getStatus()).isEqualTo((fromBrief && expected == Status.FAILED) ? Status.PARTIAL : expected);
			assertThat(run(card).getReply().startsWith("Your brief.")).isEqualTo(fromBrief);
		}
	}

	@Test
	void remembersWhatTheUserDidNotWant() {
		Card denied = events(true, false);
		approvals.deny(user, denied.id());
		Card approved = events(false, false);
		approvals.approve(approved, Map.of(1, approved.events().getFirst().values()));

		assertThat(approvals.unwanted(user, List.of("m1"))).extracting(event -> event.values().title())
			.containsExactlyInAnyOrder("Alpha wallaby", "Beta", "Beta");
		assertThat(approvals.unwanted(user, List.of("m2"))).isEmpty();
		assertThat(approvals.unwanted(UUID.randomUUID(), List.of("m1"))).isEmpty();
	}

	@Test
	void knowsAddressesThatNobodyReads() {
		for (String address : List.of("noreply@example.com", "no-reply-42@example.com", "do_not_reply@example.com")) {
			assertThat(new Card(null, null, Action.SEND_REPLY, State.WAITING, new Draft("m", "t", address, null, "s", "x"), List.of(), false, null, null, null)
				.noReplyAddress()).as(address).isTrue();
		}
		assertThat(card(conversation, "x").noReplyAddress()).isFalse();
	}

}
