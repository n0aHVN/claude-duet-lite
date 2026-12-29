package com.claudeduet.grounding;

import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.grounding.ReadItems.Added;
import com.claudeduet.persistence.Evidence;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class ReadItemsTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final String EMAIL = """
			{"source_id":"gmail:ID","retrieved_at":"2026-12-26T09:00:00Z","excerpt":"Preview of ID","metadata":
			{"sender":"Lan <lan@example.com>","subject":"Subject ID","date":"2026-12-25T01:30:00Z"},"missing_fields":[]}""";

	private static final String EVENT = """
			{"source_id":"calendar:e1","retrieved_at":"2026-12-26T09:00:00Z","excerpt":"","metadata":{"title":"Alpha review",
			"start":"2026-12-26T14:00:00+07:00","end":"2026-12-26T15:00:00+07:00","time_zone":"Asia/Ho_Chi_Minh",
			"all_day":false},"missing_fields":["excerpt"]}""";

	private final ReadItems items = new ReadItems(Map.of(), ZONE);

	private static JsonNode content(String... records) {
		return JsonMapper.shared().readTree("{\"records\":[" + String.join(",", records) + "]}");
	}

	private static String email(String id) {
		return EMAIL.replace("ID", id);
	}

	private static String opened(String id, String text, boolean truncated) {
		return email(id).replace("Preview of " + id, text).replace("\"metadata\"", "\"truncated\":" + truncated + ",\"metadata\"");
	}

	@Test
	void anItemKeepsItsLabelForTheWholeRun() {
		Added first = items.add(content(email("a"), email("b")), false);
		Added second = items.add(content(email("b"), EVENT), false);
		Added open = items.add(content(opened("b", "Whole text", false)), true);

		assertThat(first.items().valueStream().map(item -> item.path("label").asString())).containsExactly("S1", "S2");
		assertThat(second.items().valueStream().map(item -> item.path("label").asString())).containsExactly("S2", "S3");
		assertThat(open.items().get(0).path("label").asString()).isEqualTo("S2");
		assertThat(open.items().get(0).toString()).contains("Whole text", "\"truncated\":false");
		assertThat(items.labels()).containsExactlyInAnyOrder("S1", "S2", "S3");
	}

	@Test
	void theModelNeverSeesAnIdOfGoogle() {
		assertThat(items.add(content(email("a").replace("Subject a", "Hi").replace("Preview of a", "Text"), EVENT), false).items().toString())
			.doesNotContain("gmail:", "calendar:", "source_id", "\"id\"");
	}

	@Test
	void knowsWhatIsNew() {
		assertThat(items.add(content(email("a")), false).somethingNew()).isTrue();
		assertThat(items.add(content(email("a")), false).somethingNew()).isFalse();
		assertThat(items.add(content(opened("a", "Whole", true)), true).somethingNew()).isTrue();
		assertThat(items.add(content(opened("a", "Whole", true)), true).somethingNew()).isFalse();
		assertThat(items.add(content(), false).somethingNew()).isFalse();
		assertThat(items.anyTruncated()).isTrue();
	}

	@Test
	void aWorkerSeesTheBeginningOfAnOpenedEmail() {
		items.add(content(opened("a", "x".repeat(30) + "END", false), email("b")), true);
		items.add(content(email("a"), EVENT), false);

		JsonNode view = items.view(30);

		assertThat(view.valueStream().map(item -> item.path("label").asString())).containsExactly("S1", "S2", "S3");
		assertThat(view.get(0).path("excerpt").asString()).as("a later list must not hide the text").isEqualTo("x".repeat(30));
		assertThat(view.get(0).path("truncated").asBoolean()).isTrue();
		assertThat(view.get(0).path("opened").asBoolean()).isTrue();
		assertThat(view.get(2).has("opened")).isFalse();
		assertThat(view.toString()).doesNotContain("gmail:", "calendar:", "\"id\"");
	}

	@Test
	void givesOneSourceAtAChosenPlace() {
		UUID run = UUID.randomUUID();
		items.add(content(email("a"), EVENT), false);

		Evidence event = items.evidence(run, 7, "S2");

		assertThat(event.getSourceId()).isEqualTo("calendar:e1");
		assertThat(event.getKey().position()).isEqualTo(7);
	}

	@Test
	void onlyAnEmailHasAnIdToOpen() {
		items.add(content(email("a"), EVENT), false);

		assertThat(items.emailId("S1")).contains("a");
		assertThat(items.emailId("S2")).isEmpty();
		assertThat(items.emailId("S9")).isEmpty();
		assertThat(items.emailId("a")).isEmpty();
	}

	@Test
	void sourcesAndEvidenceFollowTheOrderOfTheAnswer() {
		UUID run = UUID.randomUUID();
		items.add(content(email("a"), email("b"), EVENT), false);

		List<String> labels = List.of("S3", "S1", "S3");

		assertThat(items.evidence(run, labels)).extracting(Evidence::getSourceId).containsExactly("calendar:e1", "gmail:a");
	}

	@Test
	void findsWordsOnlyInTheTextOfAnOpenedEmail() {
		items.add(content(email("a")), false);
		String text = content(email("a")).path("records").path(0).path("excerpt").asString();
		assertThat(items.isOpened("S1")).isFalse();
		assertThat(items.find("S1", text)).isEmpty();

		items.add(content(email("a")), true);
		// A later search gives the preview again
		items.add(content(email("a")), false);

		assertThat(items.isOpened("S1")).isTrue();
		assertThat(items.find("S1", text)).isPresent();
		assertThat(items.find("S1", "words that are not there")).isEmpty();
		assertThat(items.find("S9", text)).isEmpty();
	}

	@Test
	void openedEmailsComeFirstAndKnownItemsWereNotRead() {
		ReadItems before = new ReadItems(Map.of(), ZONE);
		before.add(content(email("k")), false);
		Map<String, Evidence> known = new LinkedHashMap<>();
		known.put("S1", before.evidence(UUID.randomUUID(), List.of("S1")).getFirst());
		ReadItems later = new ReadItems(known, ZONE);

		assertThat(later.labels()).containsExactly("S1");
		assertThat(later.readLabels()).isEmpty();
		assertThat(later.emailId("S1")).contains("k");

		later.add(content(email("a"), email("k")), false);
		later.add(content(opened("k", "Whole", false)), true);

		assertThat(later.readLabels()).containsExactly("S1", "S2");
		assertThat(later.count(SourceType.GMAIL)).isEqualTo(2);
		assertThat(later.count(SourceType.CALENDAR)).isZero();
		assertThat(later.openedEmails()).isEqualTo(1);
		assertThat(later).hasToString("ReadItems[2]");
	}

}
