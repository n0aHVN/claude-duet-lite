package com.claudeduet.llm;

import com.claudeduet.llm.OutputValidator.Result;
import com.claudeduet.llm.OutputValidator.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static com.claudeduet.llm.Outputs.EMAIL;
import static com.claudeduet.llm.Outputs.MEETING;
import static com.claudeduet.llm.Outputs.NOTHING_FOUND;
import static org.assertj.core.api.Assertions.assertThat;

class OutputValidatorTests {

	private final OutputValidator<EmailAnalysis> validator = new OutputValidator<>(
			PromptTemplate.load("email-analysis", "v1").schema(), EmailAnalysis.class);

	private Result<EmailAnalysis> validate(String output) {
		return validator.validate(output, analysis -> EmailRules.check(analysis, EMAIL));
	}

	private Result<EmailAnalysis> changed(String from, String to) {
		assertThat(MEETING).contains(from);
		return validate(MEETING.replace(from, to));
	}

	@Test
	void acceptsACompleteAnswer() {
		Result<EmailAnalysis> result = validate(MEETING);

		assertThat(result.errors()).isEmpty();
		assertThat(result.valid()).isTrue();
		assertThat(result.value().meeting().startTime()).isEqualTo("10:00");
	}

	@Test
	void acceptsAnEmailWithNothingToExtract() {
		assertThat(validate(NOTHING_FOUND).valid()).isTrue();
	}

	@Test
	void acceptsAMissingEndTime() {
		assertThat(changed("\"11:00\"", "\"unknown\"").valid()).isTrue();
	}

	@ParameterizedTest
	@ValueSource(strings = { "Here is the answer", "", "```json\n{}\n```", "{\"status\":\"ok\"" })
	void rejectsTextThatIsNotJson(String output) {
		Result<EmailAnalysis> result = validate(output);

		assertThat(result.valid()).isFalse();
		assertThat(result.value()).isNull();
	}

	@Test
	void rejectsTextAfterTheObject() {
		assertThat(validate(MEETING + " Done!").failedAt()).isEqualTo(Step.JSON);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			"priority":"normal"  | "priority":"urgent"
			"priority":"normal", | ''
			"announced":true     | "announced":"true"
			"status":"ok"        | "status":"ok","extra":1
			""")
	void rejectsAnswersThatBreakTheSchema(String from, String to) {
		assertThat(changed(from, to).failedAt()).isEqualTo(Step.SCHEMA);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			"11:00","time          | "09:00","time      | end_time must be after
			"11:00","time          | "10:00","time      | end_time must be after
			2026-12-25             | 2026-02-30         | meeting.date
			2026-12-25             | 25/12/2026         | meeting.date
			"start_time":"10:00"   | "start_time":"25:00" | meeting.start_time
			"start_time":"10:00"   | "start_time":"10am"  | meeting.start_time
			Asia/Ho_Chi_Minh       | Asia/Saigon City   | time_zone
			Asia/Ho_Chi_Minh       | unknown            | time_zone must be given
			Mời bạn họp từ 10:00   | Mời bạn họp từ 9:00 | evidence_quote
			"Mời bạn họp từ 10:00 đến 11:00" | ""       | evidence_quote
			"priority":"normal"    | "priority":"unknown" | priority cannot be unknown
			"announced":true       | "announced":false  | announced is false
			"status":"ok"          | "status":"cannot_extract" | status is cannot_extract
			""")
	void rejectsAnswersThatBreakABusinessRule(String from, String to, String error) {
		Result<EmailAnalysis> result = changed(from, to);

		assertThat(result.failedAt()).isEqualTo(Step.RULES);
		assertThat(result.errors()).anyMatch(message -> message.contains(error));
	}

	@ParameterizedTest
	@ValueSource(strings = { "mang theo <báo cáo>", "mang theo &lt;báo cáo&gt;", "11:00 &amp; mang", "Họp Alpha sáng mai" })
	void acceptsQuotesFromTheSubjectAndEscapedText(String quote) {
		assertThat(changed("Mời bạn họp từ 10:00 đến 11:00", quote).valid()).isTrue();
	}

}
