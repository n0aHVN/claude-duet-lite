package com.claudeduet.grounding;

import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class FoundEntriesTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static FoundEntries entries(String... records) {
		return FoundEntries.of(JsonMapper.shared()
			.readTree("{\"status\":\"OK\",\"more_available\":true,\"records\":[" + String.join(",", records) + "]}"), ZONE);
	}

	private static String record(String id, String metadata, String missing) {
		return """
				{"source_id":"%s","source_type":"X","provider_id":"p","retrieved_at":"2026-12-25T00:00:00Z",
				"excerpt":"text","metadata":%s,"missing_fields":[%s]}""".formatted(id, metadata, missing);
	}

	@Test
	void showsAnEmailInTheTimeOfTheUser() {
		FoundEntries found = entries(record("gmail:m1",
				"{\"sender\":\"Lan <lan@example.com>\",\"subject\":\"Budget\",\"date\":\"2026-12-24T18:30:00Z\"}", ""));

		assertThat(found.sourceLine("gmail:m1"))
			.isEqualTo("Email from Lan <lan@example.com>, \"Budget\", 2026-12-25 01:30");
		JsonNode entry = JsonMapper.shared().readTree(found.forModel()).path(0);
		assertThat(entry.path("date").asString()).isEqualTo("2026-12-25 01:30 (Friday)");
		assertThat(entry.propertyNames()).containsExactlyInAnyOrder("id", "sender", "subject", "date", "excerpt",
				"missing_fields");
		assertThat(found.moreAvailable()).isTrue();
		assertThat(found.ids()).containsExactly("gmail:m1");
	}

	@Test
	void showsAnEventOfAnotherZoneInTheTimeOfTheUser() {
		FoundEntries found = entries(record("calendar:e1", """
				{"title":"Alpha","start":"2026-12-25T09:00:00+01:00","end":"2026-12-25T10:00:00+01:00",
				"time_zone":"Europe/Berlin","all_day":false}""", ""));

		assertThat(found.sourceLine("calendar:e1")).isEqualTo("Event \"Alpha\", 2026-12-25 15:00");
		assertThat(found.forModel()).contains("2026-12-25 16:00").doesNotContain("Berlin");
	}

	@Test
	void aWholeDayEndsOnItsLastDay() {
		FoundEntries found = entries(record("calendar:e1",
				"{\"title\":\"Trip\",\"start\":\"2026-12-25\",\"end\":\"2026-12-27\",\"all_day\":true}", ""));

		assertThat(found.sourceLine("calendar:e1")).isEqualTo("Event \"Trip\", 2026-12-25");
		assertThat(found.forModel()).contains("2026-12-26").doesNotContain("2026-12-27");
	}

	@Test
	void namesWhatIsMissing() {
		FoundEntries found = entries(record("gmail:m1", "{}", "\"sender\",\"subject\",\"date\""),
				record("calendar:e1", "{}", "\"title\",\"start\""));

		assertThat(found.sourceLine("gmail:m1")).isEqualTo("Email from unknown sender, no subject, no date");
		assertThat(found.sourceLine("calendar:e1")).isEqualTo("Event no title, no start");
		assertThat(found.size()).isEqualTo(2);
		assertThat(found).hasToString("FoundEntries[2]");
	}

}
