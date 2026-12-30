package com.claudeduet.approval;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.approval.EventToMove.Kind;
import com.claudeduet.approval.EventToMove.Result;
import com.claudeduet.approval.EventToMove.Wanted;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventToMoveTests {

	private static final LocalDateTime NOW = LocalDateTime.parse("2027-01-08T10:00");

	private static final LocalDate MONDAY = LocalDate.of(2027, 1, 11);

	private static final LocalTime NINE_PM = LocalTime.of(21, 0);

	private static final LocalDateTime NEW = LocalDateTime.parse("2027-01-12T22:00");

	private static final Wanted ALPHA = new Wanted("Alpha meeting", MONDAY, NINE_PM, NEW);

	private static final Wanted ALPHA_WITHOUT_OLD_TIME = new Wanted("Alpha meeting", null, null, NEW);

	private final EventCalendar calendar = mock(EventCalendar.class);

	private static Busy event(String id, String title, LocalDateTime start) {
		return new Busy(id, title, start, start.plusHours(1), false);
	}

	private void onTheOldDay(Busy... events) {
		when(calendar.around(any(), any(), any())).thenReturn(Optional.of(List.of(events)));
	}

	private void withTheWord(Busy... events) {
		when(calendar.search(any(), eq("alpha"), any(), any())).thenReturn(Optional.of(List.of(events)));
	}

	private void facts(boolean own, boolean guests, boolean repeated, boolean allDay, LocalDateTime end) {
		when(calendar.find(any(), eq("e1")))
			.thenReturn(Optional.of(new ExistingEvent("e1", "v1", end.minusHours(1), end, allDay, own, guests, repeated)));
	}

	private Result find(Wanted wanted, String answer, Busy... newDay) {
		return new EventToMove(calendar).find(UUID.randomUUID(), wanted, List.of(newDay), answer, NOW);
	}

	@Test
	void findsTheEventAtTheOldTime() {
		onTheOldDay(event("e1", "Alpha sync", MONDAY.atTime(NINE_PM)), event("e2", "Alpha lunch", MONDAY.atTime(12, 0)),
				event("e3", "Beta", MONDAY.atTime(NINE_PM)));
		facts(true, false, false, false, MONDAY.atTime(22, 0));

		Result found = find(ALPHA, null);

		assertThat(found.kind()).isEqualTo(Kind.ONE);
		assertThat(found.event().id()).isEqualTo("e1");
		assertThat(found.title()).isEqualTo("Alpha sync");
		verify(calendar, never()).search(any(), any(), any(), any());
	}

	@Test
	void searchesTheNextYearWhenTheOldTimeIsNotNamed() {
		withTheWord(event("e1", "Alpha sync", MONDAY.atTime(NINE_PM)), event("e2", "Dinner with Alphonse", MONDAY.atTime(12, 0)));
		facts(true, false, false, false, MONDAY.atTime(22, 0));

		assertThat(find(ALPHA_WITHOUT_OLD_TIME, null).kind()).isEqualTo(Kind.ONE);
		verify(calendar).search(any(), eq("alpha"), eq(NOW), eq(NOW.plusYears(1)));
	}

	@Test
	void withoutAnEventTheMeetingIsNew() {
		onTheOldDay(event("e1", "Alpha", MONDAY.atTime(12, 0)));
		assertThat(find(ALPHA, null).kind()).isEqualTo(Kind.NONE);

		assertThat(find(new Wanted("Alpha", NOW.toLocalDate().minusDays(1), null, NEW), null).kind()).as("over").isEqualTo(Kind.NONE);
		verify(calendar, never()).find(any(), any());
	}

	@Test
	void anEventAtTheNewTimeNeedsNoMove() {
		assertThat(find(ALPHA, null, event("e1", "Alpha", NEW)).kind()).isEqualTo(Kind.ALREADY_MOVED);

		onTheOldDay(event("e1", "Alpha", MONDAY.atTime(NINE_PM)));
		facts(true, false, false, false, MONDAY.atTime(22, 0));
		assertThat(find(ALPHA, null, event("e1", "Alpha", NEW.minusHours(1))).kind()).as("another time").isEqualTo(Kind.ONE);
	}

	@Test
	void ofSeveralTheUserChooses() {
		withTheWord(event("e1", "Alpha sync", MONDAY.atTime(NINE_PM)), event("e2", "Alpha lunch", MONDAY.plusDays(2).atTime(12, 0)));
		facts(true, false, false, false, MONDAY.atTime(22, 0));

		Result question = find(ALPHA_WITHOUT_OLD_TIME, null);
		assertThat(question.kind()).isEqualTo(Kind.SEVERAL);
		assertThat(question.several()).extracting(Busy::title).containsExactly("Alpha sync", "Alpha lunch");
		assertThat(find(ALPHA_WITHOUT_OLD_TIME, "the usual one").kind()).isEqualTo(Kind.SEVERAL);
	}

	@ParameterizedTest
	@ValueSource(strings = { "Monday at 21:00", "the one on Monday", "9 pm", "9pm please", "11/01", "11/1/2027", "2027-01-11", "21h",
			"thứ Hai lúc 21h00", "Mon" })
	void takesTheOneThatTheAnswerNames(String answer) {
		withTheWord(event("e1", "Alpha sync", MONDAY.atTime(NINE_PM)), event("e2", "Alpha lunch", MONDAY.plusDays(2).atTime(12, 0)));
		facts(true, false, false, false, MONDAY.atTime(22, 0));

		assertThat(find(ALPHA_WITHOUT_OLD_TIME, answer).kind()).isEqualTo(Kind.ONE);
	}

	@Test
	void someEventsAreNotMoved() {
		onTheOldDay(event("e1", "Alpha", MONDAY.atTime(NINE_PM)));
		LocalDateTime end = MONDAY.atTime(22, 0);
		facts(false, false, false, false, end);
		assertThat(find(ALPHA, null).kind()).as("of somebody else").isEqualTo(Kind.NOT_MOVABLE);
		facts(true, true, false, false, end);
		assertThat(find(ALPHA, null).kind()).as("guests").isEqualTo(Kind.NOT_MOVABLE);
		facts(true, false, true, false, end);
		assertThat(find(ALPHA, null).kind()).as("repeated").isEqualTo(Kind.NOT_MOVABLE);
		facts(true, false, false, true, end);
		assertThat(find(ALPHA, null).kind()).as("all day").isEqualTo(Kind.NOT_MOVABLE);
		facts(true, false, false, false, NOW);
		assertThat(find(ALPHA, null).kind()).as("over").isEqualTo(Kind.NOT_MOVABLE);
	}

	@Test
	void anIncompleteAnswerIsNoAnswer() {
		when(calendar.around(any(), any(), any())).thenReturn(Optional.empty());
		assertThat(find(ALPHA, null).kind()).isEqualTo(Kind.UNREADABLE);
		when(calendar.search(any(), any(), any(), any())).thenReturn(Optional.empty());
		assertThat(find(ALPHA_WITHOUT_OLD_TIME, null).kind()).isEqualTo(Kind.UNREADABLE);

		onTheOldDay(event("e1", "Alpha", MONDAY.atTime(NINE_PM)));
		when(calendar.find(any(), any())).thenReturn(Optional.empty());
		assertThat(find(ALPHA, null).kind()).as("gone a moment later").isEqualTo(Kind.UNREADABLE);
	}

}
