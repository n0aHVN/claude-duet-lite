package com.claudeduet.common;

import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserClockTests {

	@Test
	void usesTheZoneOfTheSettingOrOfThisComputer() {
		assertThat(UserClock.of("Asia/Ho_Chi_Minh").getZone()).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
		assertThat(UserClock.of("").getZone()).isEqualTo(ZoneId.systemDefault());
	}

	@Test
	void namesTheWeekdayInTheZoneOfTheUser() {
		assertThat(UserClock.describe(Instant.parse("2026-12-26T18:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh")))
			.isEqualTo("Sunday 2026-12-27T01:00:00+07:00 (Asia/Ho_Chi_Minh)");
	}

}
