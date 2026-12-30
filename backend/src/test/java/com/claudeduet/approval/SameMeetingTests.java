package com.claudeduet.approval;

import java.time.LocalDateTime;
import java.util.List;

import com.claudeduet.approval.EventValues.Overlap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class SameMeetingTests {

	private static LocalDateTime at(String time) {
		return LocalDateTime.parse(time);
	}

	@ParameterizedTest
	@CsvSource({ "Alpha meeting, 2026-12-31T10:00, alpha  Meeting, 2026-12-31T15:00, true",
			"Alpha meeting, 2026-12-31T10:00, Alpha meeting, 2027-01-01T10:00, false",
			"Alpha meeting, 2026-12-31T10:00, Project Alpha sync, 2026-12-31T10:00, true",
			"Alpha meeting, 2026-12-31T10:00, Project Alpha sync, 2026-12-31T11:00, false",
			"Alpha meeting, 2026-12-31T10:00, Beta meeting, 2026-12-31T10:00, false",
			"Họp Beta, 2026-12-31T10:00, HỌP BETA, 2026-12-31T15:00, true",
			"Họp Beta, 2026-12-31T10:00, Cuộc họp Gamma, 2026-12-31T10:00, false",
			"Họp nhóm, 2026-12-31T10:00, Họp tuần, 2026-12-31T10:00, false" })
	void comparesTitleAndStart(String one, String start, String other, String otherStart, boolean same) {
		assertThat(SameMeeting.is(one, at(start), other, at(otherStart))).isEqualTo(same);
	}

	@Test
	void theSameLettersInAnotherFormAreTheSameTitle() {
		assertThat(SameMeeting.is("H\u1ecdp Beta", at("2026-12-31T10:00"), "Ho\u0323p Beta", at("2026-12-31T15:00"))).isTrue();
	}

	@Test
	void namesEventsAtTheSameTime() {
		LocalDateTime ten = at("2026-12-31T10:00");
		List<Busy> events = List.of(new Busy("e1", "before", ten.minusHours(1), ten, false),
				new Busy("e2", "Design review", ten.plusMinutes(30), ten.plusHours(2), false),
				new Busy("e1", "birthday", at("2026-12-31T00:00"), at("2027-01-01T00:00"), true),
				new Busy("e1", "after", ten.plusHours(1), ten.plusHours(2), false));

		assertThat(SameMeeting.overlaps(events, ten, ten.plusHours(1)))
			.containsExactly(new Overlap("Design review", ten.plusMinutes(30), ten.plusHours(2)));
	}

}
