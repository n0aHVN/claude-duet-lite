package com.claudeduet.approval;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.claudeduet.approval.EventRules.Problem;
import com.claudeduet.approval.InvalidEventsException.EventProblem;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.persistence.Approval;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

@ExtendWith(OutputCaptureExtension.class)
class EventMakerTests extends IntegrationTest {

	private static final LocalDateTime TEN = LocalDate.now().plusDays(7).atTime(10, 0);

	@Autowired
	private EventMaker maker;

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

	private Card card;

	@BeforeEach
	void aCardWithTwoEventsWaits() {
		browser.signIn(FakeGoogle.ANNA);
		user = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
		conversation = conversations.save(new Conversation(user)).getId();
		Run run = new Run(user, "Add them", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Please check it.");
		card = approvals.save(runs.save(run), new EventsDraft(false, false, List.of(event("Alpha wallaby", TEN), event("Beta", TEN.plusHours(4)))));
	}

	private static EventsDraft.Event event(String title, LocalDateTime start) {
		return new EventsDraft.Event("m1", new EventValues(title, start, start.plusHours(1), "Asia/Ho_Chi_Minh", "Room 3",
				"From an email.", true, List.of()));
	}

	private static EventInput shown(Card.Event event) {
		EventValues values = event.values();
		return new EventInput(event.position(), values.title(), values.start().toString(), values.end().toString(), values.location());
	}

	private Card approve() {
		return maker.approve(user, card.id(), card.events().stream().map(EventMakerTests::shown).toList()).orElseThrow();
	}

	private Card now() {
		return approvals.find(user, card.id()).orElseThrow();
	}

	private String stopReason() {
		return runs.findById(card.runId()).orElseThrow().getStopReason();
	}

	private static List<String> results(Card card) {
		return card.events()
			.stream()
			.map(event -> event.state() + ((event.reason() != null) ? " " + event.reason() : ""))
			.toList();
	}

	private List<String> createdTitles() {
		return google.created.stream().map(event -> event.path("summary").asString()).toList();
	}

	private void inTheCalendar(String title, LocalDateTime start) {
		google.addEvent("other", title, start.atOffset(ZoneOffset.ofHours(7)), start.plusHours(1).atOffset(ZoneOffset.ofHours(7)), Map.of());
	}

	/** Approved by a process that is gone. */
	private void interrupted(int startedEvents) {
		assertThat(approvals.approve(card, Map.of(1, card.events().get(0).values(), 2, card.events().get(1).values()))).isTrue();
		for (int position = 1; position <= startedEvents; position++) {
			approvals.started(card.id(), position);
		}
		jdbc.update("UPDATE approval SET created_at = now() - interval '5 minutes', decided_at = now() - interval '61 seconds' WHERE decided_at IS NOT NULL");
	}

	@Test
	void createsTheApprovedEventsOnce(CapturedOutput output) {
		Card done = approve();

		assertThat(done.state()).isEqualTo(Approval.State.SENT);
		assertThat(results(done)).containsExactly("DONE", "DONE");
		assertThat(createdTitles()).containsExactly("Alpha wallaby", "Beta");
		assertThat(google.created.getFirst().path("start").path("dateTime").asString()).startsWith(TEN.toString());
		assertThat(stopReason()).isEqualTo("CALENDAR_CHANGED");
		assertThat(jdbc.queryForList("SELECT step_key || ' ' || status FROM run_step ORDER BY step_key", String.class))
			.containsExactly("create-event-1 DONE", "create-event-2 DONE");

		assertThat(results(approve())).containsExactly("DONE", "DONE");
		assertThat(google.createRequests).hasSize(2);
		assertThat(jdbc.queryForList("SELECT name || coalesce(sanitized_args::text, '') FROM span", String.class).toString()
				+ output.getAll()).doesNotContain("wallaby", "Room 3");
	}

	@Test
	void createsAnEventWithoutAnEmailOnce() {
		Run run = new Run(user, "Add lunch", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Please check it.");
		card = approvals.save(runs.save(run), EventsDraft.of(new EventsDraft.Event(null, event("Lunch", TEN).values())));

		assertThat(results(approve())).containsExactly("DONE");
		approve();
		assertThat(createdTitles()).containsExactly("Lunch");
	}

	@Test
	void createsOnlyTickedEventsWithTheValuesOfTheCard() {
		Card done = maker.approve(user, card.id(),
				List.of(new EventInput(2, " Beta 2 ", TEN.plusHours(5).toString(), TEN.plusHours(6).toString(), ""))).orElseThrow();

		assertThat(createdTitles()).containsExactly("Beta 2");
		assertThat(google.created.getFirst().has("location")).isFalse();
		assertThat(done.events()).extracting(Card.Event::ticked).containsExactly(false, true);
		assertThat(results(done)).containsExactly("PROPOSED", "DONE");
		assertThat(done.events().get(1).values().start()).isEqualTo(TEN.plusHours(5));
		assertThat(jdbc.queryForObject("SELECT sanitized_args::text FROM span WHERE outcome = 'SENDING'", String.class))
			.contains("\"ticked\": 1", "\"edited\": 1", "\"proposed\": 2");
	}

	@Test
	void ofTwoPressesOneCounts() {
		Stream.generate(() -> CompletableFuture.runAsync(this::approve, Thread::startVirtualThread))
			.limit(2)
			.toList()
			.forEach(CompletableFuture::join);

		assertThat(google.createRequests).hasSize(2);
	}

	@Test
	void valuesThatCannotBeCreatedKeepTheCardOpen() {
		EventInput good = shown(card.events().getFirst());
		String past = "2020-01-01T10:00";

		assertThat(problems(List.of())).containsExactly(new EventProblem(null, Problem.NOTHING_TICKED));
		assertThat(problems(List.of(good, good, new EventInput(3, "x", good.start(), good.end(), ""),
				new EventInput(2, "", past, past, ""))))
			.containsExactly(new EventProblem(1, Problem.UNKNOWN_POSITION), new EventProblem(3, Problem.UNKNOWN_POSITION),
					new EventProblem(2, Problem.TITLE));
		assertThat(now().state()).isEqualTo(Approval.State.WAITING);
		assertThat(google.createRequests).isEmpty();
	}

	private List<EventProblem> problems(List<EventInput> events) {
		return catchThrowableOfType(InvalidEventsException.class, () -> maker.approve(user, card.id(), events)).getProblems();
	}

	@Test
	void aProblemWithOneEventDoesNotStopTheOther() {
		google.createFailures.add(new Failure(400, "invalid", null));

		Card done = approve();

		assertThat(results(done)).containsExactly("NOT_DONE REFUSED", "DONE");
		assertThat(stopReason()).isEqualTo("CALENDAR_PARTLY_CHANGED");
		assertThat(runs.findById(card.runId()).orElseThrow().getReply()).contains("I added this to your calendar: \"Beta\"",
				"I did not add this: \"Alpha wallaby\"");
	}

	@Test
	void aMeetingThatAppearedInTheMeantimeIsNotCreatedAgain() {
		inTheCalendar("Alpha Wallaby", TEN.plusHours(8));

		assertThat(results(approve())).containsExactly("NOT_DONE ALREADY_THERE", "DONE");
		assertThat(createdTitles()).containsExactly("Beta");
	}

	@Test
	void withoutTheCalendarNothingIsCreated() {
		google.readFailures.add(new Failure(403, "forbidden", null));
		google.readFailures.add(new Failure(403, "forbidden", null));

		assertThat(results(approve())).containsExactly("NOT_DONE CALENDAR_UNREADABLE", "NOT_DONE CALENDAR_UNREADABLE");
		assertThat(google.createRequests).isEmpty();
		assertThat(stopReason()).isEqualTo("CALENDAR_NOT_CHANGED");
	}

	@Test
	void anUnclearAnswerIsLookedUpAndNeverTriedAgain() {
		google.creating = Sending.ANSWER_LOST;
		assertThat(results(approve())).containsExactly("DONE", "DONE");
		assertThat(google.createRequests).hasSize(2);
	}

	@Test
	void anEventThatIsNotFoundAfterAnUnclearAnswerIsNotKnown() {
		google.creating = Sending.REQUEST_LOST;
		assertThat(results(approve())).containsExactly("UNKNOWN", "UNKNOWN");
		assertThat(google.createRequests).hasSize(2);
		assertThat(stopReason()).isEqualTo("CALENDAR_UNKNOWN");
	}

	@Test
	void afterSixtySecondsNoFurtherEventIsStarted() {
		google.duringCreate = () -> jdbc
			.update("UPDATE approval SET created_at = now() - interval '5 minutes', decided_at = now() - interval '61 seconds' WHERE decided_at IS NOT NULL");
		assertThat(results(approve()).getFirst()).isEqualTo("DONE");
		assertThat(google.createRequests).hasSize(1);
	}

	@Test
	void anInterruptedCardGetsItsResultWithoutANewRequest() {
		interrupted(1);
		maker.settle(conversation);
		assertThat(results(now())).as("not found, so not created").containsExactly("NOT_DONE TOO_LATE", "NOT_DONE TOO_LATE");
		assertThat(google.createRequests).isEmpty();
	}

	@Test
	void anInterruptedEventThatIsThereCounts() {
		interrupted(1);
		google.addEvent("cdl" + card.id().toString().replace("-", "") + "1", "Alpha", TEN.atOffset(ZoneOffset.ofHours(7)),
				TEN.plusHours(1).atOffset(ZoneOffset.ofHours(7)), Map.of());
		maker.settle(conversation);
		assertThat(results(now())).containsExactly("DONE", "NOT_DONE TOO_LATE");
		assertThat(google.createRequests).isEmpty();
	}

	@Test
	void theExecutorRefusesWhatWasNotApproved() {
		EventValues alpha = card.events().getFirst().values();
		assertThat(call(1, alpha.title())).as("still waits").isEqualTo("PERMISSION_DENIED");
		assertThat(approvals.approve(card, Map.of(1, alpha))).isTrue();

		assertThat(call(1, "Another title")).isEqualTo("PERMISSION_DENIED");
		assertThat(call(2, "Beta")).as("not ticked").isEqualTo("PERMISSION_DENIED");
		assertThat(google.createRequests).isEmpty();
		assertThat(call(1, alpha.title())).isNull();
		assertThat(call(1, alpha.title())).as("a second time").isEqualTo("RESULT_UNKNOWN");
		assertThat(google.createRequests).hasSize(1);
	}

	@Test
	void aChangedRowIsNotCreated() {
		assertThat(approvals.approve(card, Map.of(1, card.events().getFirst().values()))).isTrue();
		jdbc.update("UPDATE calendar_change SET ticked = true");

		assertThat(call(1, "Alpha wallaby")).as("the card has another event now").isEqualTo("PERMISSION_DENIED");
		assertThat(google.createRequests).isEmpty();
	}

	private String call(int position, String title) {
		EventValues values = card.events().get(position - 1).values();
		return tools.callApproved(card.runId(), "calendar_create_event",
				Map.of("approval_id", card.id().toString(), "position", position, "title", title, "start", values.start().toString(),
						"end", values.end().toString(), "time_zone", values.zone(), "location", values.location(), "description",
						values.description()))
			.errorCode();
	}

	@Test
	void looksForOverlapsAndChangesNothing() {
		inTheCalendar("Design review", TEN.plusMinutes(30));
		EventInput alpha = shown(card.events().getFirst());

		EventMaker.EventCheck check = maker.look(user, card.id(), List.of(alpha)).orElseThrow().getFirst();
		assertThat(check.problem()).isNull();
		assertThat(check.checked()).isTrue();
		assertThat(check.overlaps()).extracting(EventValues.Overlap::title).containsExactly("Design review");

		google.readFailures.add(new Failure(403, "forbidden", null));
		assertThat(maker.look(user, card.id(), List.of(alpha)).orElseThrow().getFirst().checked()).isFalse();
		assertThat(maker.look(user, card.id(), List.of(new EventInput(1, "Alpha", alpha.end(), alpha.start(), ""))).orElseThrow()
			.getFirst().problem()).isEqualTo(Problem.END_BEFORE_START);
		assertThat(maker.look(UUID.randomUUID(), card.id(), List.of(alpha))).isEmpty();
		assertThat(now().events()).isEqualTo(card.events());
		assertThat(now().state()).isEqualTo(card.state());
	}

	/** "Gamma" is in the calendar at 08:00, and an email moves it to 09:00. The card also has a new event. */
	private void aCardWithAMoveWaits() {
		LocalDateTime old = TEN.withHour(8);
		google.addEvent("e1", "Gamma", old.atOffset(ZoneOffset.ofHours(7)), old.plusHours(1).atOffset(ZoneOffset.ofHours(7)), Map.of());
		EventValues move = new EventValues("Gamma", old.plusHours(1), old.plusHours(2), "Asia/Ho_Chi_Minh", "", "From an email.", false,
				List.of(), old, old.plusHours(1));
		Run run = new Run(user, "Brief", conversation, null);
		run.end(Status.WAITING_APPROVAL, "APPROVAL_REQUIRED", "Please check it.");
		card = approvals.save(runs.save(run), new EventsDraft(false, false,
				List.of(new EventsDraft.Event("m1", move, new EventsDraft.Moved("e1", "\"v1\"")), event("Beta", TEN.plusHours(4)))));
	}

	@Test
	void movesAndCreatesFromOneCard(CapturedOutput output) {
		aCardWithAMoveWaits();

		assertThat(results(approve())).containsExactly("DONE", "DONE");
		approve();

		assertThat(google.moveRequests).hasSize(1);
		assertThat(google.moved.getFirst().path("start").path("dateTime").asString()).startsWith(TEN.withHour(9).toString());
		assertThat(createdTitles()).containsExactly("Beta");
		assertThat(runs.findById(card.runId()).orElseThrow().getReply()).startsWith("I changed your calendar: \"Gamma\" (new time ");
		assertThat(jdbc.queryForList("SELECT step_key || ' ' || status FROM run_step ORDER BY step_key", String.class))
			.containsExactly("create-event-2 DONE", "move-event-1 DONE");
		assertThat(jdbc.queryForList("SELECT name || coalesce(sanitized_args::text, '') FROM span", String.class).toString()
				+ output.getAll()).doesNotContain("Gamma", "\"v1", "\"e1\"");
	}

	@Test
	void onlyTheTickedMoveHappensAndOnlyItsTimeCanChange() {
		aCardWithAMoveWaits();
		EventInput gamma = shown(card.events().getFirst());
		for (EventInput wrong : List.of(new EventInput(1, "Delta", gamma.start(), gamma.end(), ""),
				new EventInput(1, "Gamma", gamma.start(), gamma.end(), "Room 1"))) {
			assertThat(problems(List.of(wrong))).extracting(EventProblem::code).containsExactly(Problem.NOT_EDITABLE);
		}

		Card done = maker.approve(user, card.id(),
				List.of(new EventInput(1, "Gamma", TEN.toString(), TEN.plusHours(1).toString(), ""))).orElseThrow();

		assertThat(results(done)).containsExactly("DONE", "PROPOSED");
		assertThat(google.moved.getFirst().path("start").path("dateTime").asString()).startsWith(TEN.toString());
		assertThat(google.created).isEmpty();
	}

	@Test
	void anEventThatWasChangedOrDeletedIsNotMoved() {
		aCardWithAMoveWaits();
		google.events.set(0, new java.util.LinkedHashMap<>(google.events.getFirst()));
		google.events.getFirst().put("etag", "\"v2\"");
		assertThat(results(approve())).containsExactly("NOT_DONE EVENT_CHANGED", "DONE");

		google.events.clear();
		aCardWithAMoveWaits();
		google.events.clear();
		assertThat(results(approve())).containsExactly("NOT_DONE EVENT_CHANGED", "DONE");
		assertThat(google.moved).isEmpty();
	}

	@Test
	void anUnclearAnswerToAMoveIsLookedUp() {
		aCardWithAMoveWaits();
		google.creating = Sending.ANSWER_LOST;
		assertThat(results(approve()).getFirst()).isEqualTo("DONE");

		google.events.clear();
		aCardWithAMoveWaits();
		google.creating = Sending.REQUEST_LOST;
		assertThat(results(approve()).getFirst()).isEqualTo("UNKNOWN");
		assertThat(google.moveRequests).hasSize(2);
	}

	@Test
	void anInterruptedMoveIsOnlyLookedUp() {
		aCardWithAMoveWaits();
		interrupted(1);

		maker.settle(conversation);

		assertThat(results(now())).as("it still has the old time").containsExactly("UNKNOWN", "NOT_DONE TOO_LATE");
		assertThat(google.moveRequests).isEmpty();
	}

	@Test
	void anApprovalToCreateDoesNotCountForAMove() {
		aCardWithAMoveWaits();
		EventValues gamma = card.events().getFirst().values();
		assertThat(approvals.approve(card, Map.of(1, gamma))).isTrue();

		assertThat(call(1, "Gamma")).isEqualTo("PERMISSION_DENIED");
		assertThat(move("e2")).as("another event").isEqualTo("PERMISSION_DENIED");
		assertThat(google.createRequests).isEmpty();
		assertThat(google.moveRequests).isEmpty();
		assertThat(move("e1")).isNull();
		assertThat(move("e1")).as("a second time").isEqualTo("RESULT_UNKNOWN");
	}

	private String move(String eventId) {
		EventValues values = card.events().getFirst().values();
		return tools.callApproved(card.runId(), "calendar_move_event",
				Map.of("approval_id", card.id().toString(), "position", 1, "event_id", eventId, "version", "\"v1\"", "start",
						values.start().toString(), "end", values.end().toString(), "time_zone", values.zone()))
			.errorCode();
	}

	@Test
	void aDeniedOrForeignCardCreatesNothing() {
		assertThat(maker.approve(UUID.randomUUID(), card.id(), List.of(shown(card.events().getFirst())))).isEmpty();
		approvals.deny(user, card.id());

		assertThat(approve().state()).isEqualTo(Approval.State.DENIED);
		assertThat(google.createRequests).isEmpty();
		assertThat(results(now())).containsExactly("PROPOSED", "PROPOSED");
	}

}
