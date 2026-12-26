package com.claudeduet.llm;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException.Reason;
import org.junit.jupiter.api.Test;

import static com.claudeduet.llm.Outputs.EMAIL;
import static com.claudeduet.llm.Outputs.MEETING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class EmailAnalyzerTests {

	private static final String WRONG_END = MEETING.replace("\"11:00\"", "\"09:00\"");

	private final List<List<Message>> requests = new ArrayList<>();

	private EmailAnalyzer answering(String... answers) {
		Deque<String> queue = new ArrayDeque<>(List.of(answers));
		return new EmailAnalyzer((messages, name, schema) -> {
			requests.add(messages);
			return new Reply(queue.remove(), "test/model", 10, 5, null);
		});
	}

	@Test
	void returnsAValidAnswerAfterOneCall() {
		Outcome<EmailAnalysis> outcome = answering(MEETING).analyze(EMAIL, ModelCallListener.NONE);

		assertThat(outcome.valid()).isTrue();
		assertThat(outcome.value().priority()).isEqualTo("normal");
		assertThat(requests).hasSize(1);
		assertThat(requests.getFirst().get(1).content()).contains("2026-12-24 08:30 (Thursday)", "Asia/Ho_Chi_Minh");
	}

	@Test
	void sendsTheExactErrorsBackOnce() {
		Outcome<EmailAnalysis> outcome = answering(WRONG_END, MEETING).analyze(EMAIL, ModelCallListener.NONE);

		assertThat(outcome.valid()).isTrue();
		assertThat(outcome.attempts()).hasSize(2);
		assertThat(requests.get(1)).hasSize(4);
		assertThat(requests.get(1).get(2)).isEqualTo(new Message("assistant", WRONG_END));
		assertThat(requests.get(1).get(3).content()).contains("meeting.end_time must be after meeting.start_time");
	}

	@Test
	void reportsASecondInvalidAnswerWithoutAThirdCall() {
		Outcome<EmailAnalysis> outcome = answering(WRONG_END, "not JSON", MEETING).analyze(EMAIL, ModelCallListener.NONE);

		assertThat(outcome.valid()).isFalse();
		assertThat(outcome.value()).isNull();
		assertThat(requests).hasSize(2);
	}

	/** Temporary failures are in {@link CheckedCallTests}. */
	@Test
	void doesNotRepeatARefusedCall() {
		EmailAnalyzer analyzer = new EmailAnalyzer((messages, name, schema) -> {
			requests.add(messages);
			throw new ModelException(Reason.REFUSED, "The model refused to answer");
		});

		assertThatExceptionOfType(ModelException.class).isThrownBy(() -> analyzer.analyze(EMAIL, ModelCallListener.NONE));
		assertThat(requests).hasSize(1);
	}

}
