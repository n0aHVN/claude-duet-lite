package com.claudeduet.workflows;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.Busy;
import com.claudeduet.approval.EventCalendar;
import com.claudeduet.approval.EventToMove;
import com.claudeduet.approval.ExistingEvent;
import com.claudeduet.approval.EventValues;
import com.claudeduet.approval.EventValues.Overlap;
import com.claudeduet.approval.EventsDraft;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.workflows.MeetingProposals.Kind;
import com.claudeduet.workflows.MeetingProposals.Note;
import com.claudeduet.workflows.MeetingProposals.Proposals;
import com.claudeduet.workflows.MeetingReader.Change;
import com.claudeduet.workflows.MeetingReader.Found;
import com.claudeduet.workflows.MeetingReader.Source;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Which meetings become proposed events, and what is said about the others. */
class MeetingProposalsTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final Instant NOW = Instant.parse("2026-11-05T03:00:00Z");

	private static final LocalDate FRIDAY = LocalDate.of(2026, 11, 6);

	private static final LocalTime TEN = LocalTime.of(10, 0);

	private static final Source OLD = new Source("E1", "m1", "Lan <lan@example.com>", "Alpha", NOW.minusSeconds(7200), "");

	private static final Source NEW = new Source("E2", "m2", "Nam <nam@example.com>", "Re: Alpha", NOW.minusSeconds(60), "");

	private final ApprovalService approvals = mock(ApprovalService.class);

	private final EventCalendar calendar = mock(EventCalendar.class);

	private final UUID user = UUID.randomUUID();

	@BeforeEach
	void anEmptyCalendar() {
		when(calendar.zone()).thenReturn(ZONE);
		when(calendar.around(any(), any(), any())).thenReturn(Optional.of(List.of()));
	}

	private static Found meeting(Source email, String title, LocalDate date, LocalTime start) {
		return new Found(email, title, date, start, null, false, null, Change.NEW, null, null);
	}

	private static Found moved(Source email, String title, LocalDate date, LocalTime start, LocalDate oldDate, LocalTime oldStart) {
		return new Found(email, title, date, start, null, false, null, Change.MOVED, oldDate, oldStart);
	}

	private Proposals prepare(boolean brief, Found... found) {
		return new MeetingProposals(approvals, calendar, new EventToMove(calendar), Duration.ofSeconds(1)).prepare(UUID.randomUUID(), user, List.of(found), brief,
				NOW, RunBudgets.defaults());
	}

	private Kind note(Found found) {
		Proposals prepared = prepare(false, found);
		assertThat(prepared.events()).isEmpty();
		return prepared.notes().getFirst().kind();
	}

	@Test
	void proposesAnEventWithADefaultLengthAndNamesOverlaps() {
		LocalDateTime start = FRIDAY.atTime(TEN);
		when(calendar.around(any(), any(), any()))
			.thenReturn(Optional.of(List.of(new Busy("e1", "Design review", start.plusMinutes(30), start.plusHours(2), false))));

		EventValues values = prepare(false, meeting(OLD, "Alpha meeting", FRIDAY, TEN)).events().getFirst().values();

		assertThat(values).isEqualTo(new EventValues("Alpha meeting", start, start.plusHours(1), ZONE.getId(), "",
				"From the email \"Alpha\" of Lan, 05/11/2026.", true,
				List.of(new Overlap("Design review", start.plusMinutes(30), start.plusHours(2)))));
	}

	@Test
	void anEndBeforeTheStartIsOnTheNextDay() {
		Found late = new Found(OLD, "Alpha", FRIDAY, LocalTime.of(22, 0), LocalTime.of(1, 0), false, null, Change.NEW, null, null);

		EventValues values = prepare(false, late).events().getFirst().values();

		assertThat(values.end()).isEqualTo(FRIDAY.plusDays(1).atTime(1, 0));
		assertThat(values.endIsDefault()).isFalse();
	}

	@Test
	void explainsWhyAMeetingIsNotProposed() {
		assertThat(note(meeting(OLD, "Alpha", null, TEN))).isEqualTo(Kind.UNCLEAR);
		assertThat(note(meeting(OLD, "Alpha", FRIDAY, null))).isEqualTo(Kind.UNCLEAR);
		assertThat(note(meeting(OLD, "Alpha", FRIDAY.minusDays(1), LocalTime.of(9, 0)))).isEqualTo(Kind.OVER);
		assertThat(note(meeting(OLD, "Alpha", FRIDAY.minusDays(5), null))).isEqualTo(Kind.OVER);
		assertThat(note(meeting(OLD, "Alpha", FRIDAY.plusYears(2), TEN))).isEqualTo(Kind.NOT_POSSIBLE);
		assertThat(note(new Found(OLD, "Alpha", FRIDAY, TEN, null, false, null, Change.CANCELLED, null, null))).isEqualTo(Kind.CANCELLED);
		verify(calendar, never()).around(any(), any(), any());
	}

	private void inTheCalendar(boolean guests, Busy... events) {
		when(calendar.around(any(), any(), any())).thenReturn(Optional.of(List.of(events)));
		when(calendar.find(any(), any())).thenReturn(Optional
			.of(new ExistingEvent("e1", "v1", events[0].start(), events[0].end(), false, true, guests, false)));
	}

	@Test
	void proposesANewTimeAndKeepsTitleAndLength() {
		LocalDateTime nine = FRIDAY.atTime(9, 0);
		inTheCalendar(false, new Busy("e1", "Project Alpha", nine, nine.plusMinutes(90), false),
				new Busy("e2", "Design review", nine.plusHours(2), nine.plusHours(3), false));

		EventsDraft.Event event = prepare(false, moved(OLD, "Alpha meeting", FRIDAY, TEN, FRIDAY, LocalTime.of(9, 0))).events().getFirst();

		assertThat(event.moved()).isEqualTo(new EventsDraft.Moved("e1", "v1"));
		EventValues values = event.values();
		assertThat(values.title()).isEqualTo("Project Alpha");
		assertThat(values.start()).isEqualTo(FRIDAY.atTime(TEN));
		assertThat(values.end()).isEqualTo(FRIDAY.atTime(11, 30));
		assertThat(values.oldStart()).isEqualTo(nine);
		assertThat(values.oldEnd()).isEqualTo(nine.plusMinutes(90));
		assertThat(values.overlaps()).as("not with itself").extracting(Overlap::title).containsExactly("Design review");
	}

	@Test
	void aMoveWithoutAnEventIsANewEvent() {
		assertThat(prepare(false, moved(OLD, "Alpha", FRIDAY, TEN, FRIDAY, LocalTime.of(9, 0))).events()).singleElement()
			.satisfies(event -> assertThat(event.moved()).isNull());
	}

	@Test
	void anEventThatMustNotBeMovedIsOnlyNamed() {
		LocalDateTime nine = FRIDAY.atTime(9, 0);
		inTheCalendar(true, new Busy("e1", "Alpha", nine, nine.plusHours(1), false));

		Proposals prepared = prepare(false, moved(OLD, "Alpha", FRIDAY, TEN, FRIDAY, null));

		assertThat(prepared.events()).isEmpty();
		assertThat(prepared.notes()).singleElement().satisfies(note -> {
			assertThat(note.kind()).isEqualTo(Kind.MOVED);
			assertThat(note.meeting().oldStart()).as("both times are shown").isEqualTo(LocalTime.of(9, 0));
		});
	}

	@Test
	void severalEventsLeadToAQuestionWithTheirNames() {
		LocalDateTime nine = FRIDAY.atTime(9, 0);
		inTheCalendar(false, new Busy("e1", "Alpha sync", nine, nine.plusHours(1), false),
				new Busy("e2", "Alpha lunch", nine.plusHours(3), nine.plusHours(4), false));

		Note question = prepare(false, moved(OLD, "Alpha", FRIDAY, TEN, FRIDAY, null)).notes().getFirst();

		assertThat(question.kind()).isEqualTo(Kind.SEVERAL);
		String text = EventText.ENGLISH.line(question);
		assertThat(text).contains("\"Alpha sync\" Friday 06/11/2026 09:00, \"Alpha lunch\" Friday 06/11/2026 12:00");
		assertThat(EventText.asksWhich(text)).isTrue();
	}

	@Test
	void proposesNothingThatIsInTheCalendarOrCannotBeChecked() {
		when(calendar.around(any(), any(), any()))
			.thenReturn(Optional.of(List.of(new Busy("e1", "Project Alpha", FRIDAY.atTime(TEN), FRIDAY.atTime(11, 0), false))));
		assertThat(note(meeting(OLD, "Alpha meeting", FRIDAY, TEN))).isEqualTo(Kind.ALREADY_THERE);
		assertThat(note(moved(OLD, "Alpha", FRIDAY, TEN, null, null))).isEqualTo(Kind.ALREADY_THERE);

		when(calendar.around(any(), any(), any())).thenReturn(Optional.empty());
		assertThat(note(meeting(OLD, "Alpha meeting", FRIDAY, TEN))).isEqualTo(Kind.CALENDAR_UNREADABLE);
	}

	@Test
	void theNewestEmailAboutAMeetingCounts() {
		Found first = meeting(OLD, "Alpha meeting", FRIDAY, TEN);

		Proposals again = prepare(false, meeting(NEW, "Alpha", FRIDAY, TEN), first);
		assertThat(again.events()).singleElement().satisfies(event -> assertThat(event.messageId()).isEqualTo("m2"));

		Proposals changed = prepare(false, first, moved(NEW, "Alpha", FRIDAY, LocalTime.of(15, 0), FRIDAY, TEN));
		assertThat(changed.events()).singleElement()
			.satisfies(event -> assertThat(event.values().start()).isEqualTo(FRIDAY.atTime(15, 0)));

		// A reminder without a time must not hide the time
		Proposals reminder = prepare(false, first, meeting(NEW, "Alpha", null, null));
		assertThat(reminder.events()).singleElement().satisfies(event -> assertThat(event.messageId()).isEqualTo("m1"));
		assertThat(reminder.notes()).isEmpty();

		assertThat(prepare(false, first, meeting(NEW, "Alpha meeting", FRIDAY.plusDays(7), TEN)).events()).hasSize(2);
	}

	@Test
	void theBriefDoesNotAskAgain() {
		Found alpha = meeting(OLD, "Alpha", FRIDAY, TEN);
		EventsDraft.Event denied = prepare(false, alpha).events().getFirst();
		when(approvals.unwanted(any(), any())).thenReturn(List.of(denied));

		assertThat(prepare(true, alpha, meeting(OLD, "Beta", FRIDAY, TEN.plusHours(3))).events())
			.extracting(event -> event.values().title())
			.containsExactly("Beta");
		assertThat(prepare(false, alpha).events()).hasSize(1);
	}

	@Test
	void theFirstFiveGoOnTheCardAndTheOthersAreNamed() {
		Proposals prepared = prepare(false, IntStream.of(17, 11, 16, 12, 15, 13, 14)
			.mapToObj(hour -> meeting(OLD, "Slot" + hour, FRIDAY, LocalTime.of(hour, 0)))
			.toArray(Found[]::new));

		assertThat(prepared.events()).extracting(event -> event.values().title()).containsExactly("Slot11", "Slot12", "Slot13", "Slot14",
				"Slot15");
		assertThat(prepared.notes()).extracting(note -> note.kind() + " " + note.meeting().title())
			.containsExactly("MORE Slot16", "MORE Slot17");
		verify(calendar, times(1)).around(any(), any(), any());
	}

	@Test
	void everyNoteHasATextInBothLanguages() {
		Found alpha = moved(OLD, "Alpha", FRIDAY, TEN, FRIDAY.minusDays(1), LocalTime.of(9, 0));
		for (Kind kind : Kind.values()) {
			for (EventText text : EventText.values()) {
				assertThat(text.line(new Note(kind, alpha))).contains("\"Alpha\"").doesNotContain("null", "%");
			}
		}
		assertThat(EventText.ENGLISH.line(new Note(Kind.MOVED, alpha)))
			.startsWith("\"Alpha\" moves from Thursday 05/11/2026 09:00 to Friday 06/11/2026 10:00.");
		assertThat(EventText.of("vi").line(new Note(Kind.UNCLEAR, meeting(OLD, "Alpha", FRIDAY, null)))).contains("06/11/2026");
	}

}
