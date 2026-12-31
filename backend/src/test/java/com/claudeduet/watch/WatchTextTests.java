package com.claudeduet.watch;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import com.claudeduet.watch.WatchText.Line;
import com.claudeduet.watch.WatchText.Problem;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WatchTextTests {

	private static final Line MINH = new Line("Minh <minh@example.com>", "Room changed", "The meeting is now in room 7.", false, 1);

	private static final Line NOBODY = new Line(null, " ", null, false, 2);

	@Test
	void takesTheLanguageOfTheUser() {
		for (String typed : new String[] { null, "", "What is new?" }) {
			assertThat(WatchText.of(typed)).isEqualTo(WatchText.ENGLISH);
		}
		assertThat(WatchText.of("Hôm nay có gì mới?")).isEqualTo(WatchText.VIETNAMESE);
		assertThat(WatchText.of("ĐƯỢC")).isEqualTo(WatchText.VIETNAMESE);
	}

	@Test
	void writesAnUrgentMessage() {
		assertThat(WatchText.ENGLISH.urgent(List.of(MINH, NOBODY))).isEqualTo("""
				Urgent: 2 new emails need you.
				- Minh, "Room changed": The meeting is now in room 7. [1]
				- unknown sender, "no subject" [2]""");
		assertThat(WatchText.ENGLISH.urgent(List.of(MINH))).startsWith("Urgent: 1 new email needs you.\n");
		assertThat(WatchText.VIETNAMESE.urgent(List.of(MINH))).startsWith("Khẩn cấp: 1 email mới cần bạn xử lý.\n- Minh, ");
	}

	@Test
	void writesAnHourlyMessageWithItsParts() {
		Line shop = new Line("shop@example.com", "Sale", "Advertising.", true, 3);

		assertThat(WatchText.ENGLISH.hourly(List.of(MINH), List.of(shop), List.of(NOBODY))).isEqualTo("""
				3 new emails since the last update.
				- Minh, "Room changed": The meeting is now in room 7. [1]
				Low priority
				- Suspicious, be careful: shop@example.com, "Sale": Advertising. [3]
				Not classified
				- unknown sender, "no subject" [2]""");
		assertThat(WatchText.ENGLISH.hourly(List.of(), List.of(shop), List.of())).startsWith("1 new email since")
			.doesNotContain("Not classified");
	}

	@Test
	void noTextOfAnEmailLooksLikeALineOfTheMessage() {
		Line trick = new Line("\"Eve\n- Boss\" <eve@example.com>", "Hi\nLow priority", "One\u2028two", false, 1);

		assertThat(WatchText.ENGLISH.urgent(List.of(trick)).lines()).hasSize(2)
			.last()
			.isEqualTo("- Eve - Boss, \"Hi Low priority\": One two [1]");
	}

	@Test
	void hasANoticeForEveryProblem() {
		for (WatchText text : WatchText.values()) {
			for (Problem problem : Problem.values()) {
				assertThat(text.problem(problem)).isNotBlank();
			}
			assertThat(text.notWatched(Instant.parse("2026-12-26T01:00:00Z"), Instant.parse("2026-12-29T02:30:00Z"),
					ZoneId.of("Asia/Ho_Chi_Minh")))
				.contains("2026-12-26 08:00", "2026-12-29 09:30");
			assertThat(text.notJudged(List.of(MINH))).contains("\n- Minh, \"Room changed\"");
		}
	}

}
