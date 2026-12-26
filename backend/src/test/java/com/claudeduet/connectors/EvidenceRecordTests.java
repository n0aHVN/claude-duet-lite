package com.claudeduet.connectors;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceRecordTests {

	private static EvidenceRecord record(String excerpt) {
		return EvidenceRecord.of(SourceType.GMAIL, "a1", excerpt, Map.of("subject", "Alpha"), List.of("sender"));
	}

	@Test
	void hasTheAgreedForm() {
		JsonNode json = JsonMapper.shared().valueToTree(ReadResult.of(List.of(record("Hi")), true));

		assertThat(json.get("status").asString()).isEqualTo("OK");
		assertThat(json.get("more_available").asBoolean()).isTrue();
		JsonNode entry = json.get("records").get(0);
		assertThat(entry.propertyNames()).containsExactlyInAnyOrder("source_id", "source_type", "provider_id",
				"retrieved_at", "excerpt", "metadata", "missing_fields");
		assertThat(entry.get("source_id").asString()).isEqualTo("gmail:a1");
		assertThat(entry.get("source_type").asString()).isEqualTo("GMAIL");
		assertThat(entry.get("retrieved_at").asString()).matches("\\d{4}-\\d\\d-\\d\\dT.*Z");
	}

	@Test
	void shortensTheExcerptWithoutBreakingACharacter() {
		assertThat(record("x".repeat(2000)).excerpt()).hasSize(500);
		assertThat(record("x".repeat(499) + "\uD83D\uDE00").excerpt()).isEqualTo("x".repeat(499));
		assertThat(record(" a\r\n\t\u00A0 b ").excerpt()).isEqualTo("a b");
	}

	@Test
	void anOpenedEmailHasMoreTextAndSaysWhetherItGoesOn() {
		EvidenceRecord whole = record("").opened(" a  b " + "x".repeat(9_000));
		assertThat(whole.excerpt()).hasSize(9_004);
		assertThat(whole.truncated()).isFalse();

		EvidenceRecord cut = record("").opened("x".repeat(9_999) + "\uD83D\uDE00");
		assertThat(cut.excerpt()).isEqualTo("x".repeat(9_999));
		assertThat(cut.truncated()).isTrue();

		assertThat(JsonMapper.shared().<JsonNode>valueToTree(whole).get("truncated").asBoolean(true)).isFalse();
	}

	@Test
	void anEmptyResultIsNotAFailure() {
		assertThat(ReadResult.of(List.of(), false).status()).isEqualTo(ReadResult.Status.EMPTY);
	}

	@Test
	void showsNoContentAsText() {
		assertThat(ReadResult.of(List.of(record("private")), false).toString()).doesNotContain("private", "Alpha", "a1");
	}

}
