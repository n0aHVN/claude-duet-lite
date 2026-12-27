package com.claudeduet.grounding;

import com.claudeduet.grounding.Passages.Passage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class PassagesTests {

	private static final String TEXT = "Hello,\r\nthe meeting moves\n  to 15:00, because the \u201CBlue\u201D room\u00A0is closed. Is 3 < 4?";

	@ParameterizedTest
	@ValueSource(strings = { "the meeting moves to 15:00", "The Meeting moves\nto 15:00", "\"the meeting moves to 15:00\"",
			"\u2026the meeting moves to 15:00\u2026" })
	void findsCopiedWordsInSpiteOfSpacesCaseAndQuotationMarks(String quote) {
		Passage found = Passages.find(quote, TEXT).orElseThrow();

		assertThat(TEXT.substring(found.start(), found.start() + found.length())).isEqualTo("the meeting moves\n  to 15:00");
	}

	@Test
	void findsOtherFormsOfTheSameSigns() {
		assertThat(Passages.find("the \"Blue\" room is closed", TEXT)).isPresent();
		assertThat(Passages.find("3 &lt; 4", TEXT)).isPresent();
	}

	@ParameterizedTest
	@ValueSource(strings = { "the meeting moves to 16:00", "", "  \"\" ", "none", "meeting.*15" })
	void doesNotFindWhatIsNotThere(String quote) {
		assertThat(Passages.find(quote, TEXT)).isEmpty();
	}

}
