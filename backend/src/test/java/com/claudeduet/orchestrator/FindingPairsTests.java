package com.claudeduet.orchestrator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class FindingPairsTests {

	private static final String START = "2027-01-11 21:00";

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			The Alpha meeting moved to 22:00             | Alpha Testing
			Phòng của buổi HỌP BETA đổi sang phòng 7     | Họp Beta
			The weekly review is cancelled               | Weekly review
			""")
	void theEmailNamesTheEvent(String email, String title) {
		assertThat(FindingPairs.sameMeeting(email, title, START)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "Moved: 11 January 2027 at 22:00", "on January 11th, 22:00", "11 Jan.", "ngày 11/01 lúc 22:00", "11/1/2027",
			"2027-01-11", "ngày 11 tháng 1" })
	void theEmailNamesTheDay(String email) {
		assertThat(FindingPairs.sameMeeting(email, "Alpha Testing", START)).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "The Gamma meeting on Wednesday, 13 January 2027 at 21:00 is cancelled", "Delta Demo on 14/01 at 21:00",
			"The meeting is on 11 February", "on 21/01", "on 11/10", "The meeting moves to 22:00" })
	void anotherMeetingAtTheSameHourIsNoPair(String email) {
		assertThat(FindingPairs.sameMeeting(email, "Alpha Testing", START)).isFalse();
	}

	@Test
	void wordsThatManyMeetingsShareAreNoName() {
		assertThat(FindingPairs.sameMeeting("The Gamma meeting is cancelled", "Alpha meeting", START)).isFalse();
		assertThat(FindingPairs.sameMeeting("The Gamma meeting is cancelled", "", "")).isFalse();
	}

}
