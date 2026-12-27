package com.claudeduet.harness;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.grounding.ReadItems;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.observability.AuditTrail;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** When and how the history of an agent gets shorter. The summary itself is in {@code AgentLoopTests}. */
class HistoryTests {

	private final ModelClient model = mock(ModelClient.class);

	private final AuditTrail audit = mock(AuditTrail.class);

	private final History history = new History(model, audit, 1000, 0.75);

	private static Message asked(String id) {
		return new Message("assistant", "", List.of(new ToolCall(id, "gmail_search_messages", "{}")), null);
	}

	private static Message found(String id, String text) {
		return Message.result(id, "{\"is_error\":false,\"items\":[{\"label\":\"S" + id + "\",\"subject\":\"Hello\",\"excerpt\":\"" + text
				+ "\"}],\"more_available\":false}");
	}

	@ParameterizedTest
	@ValueSource(doubles = { 0.69, 0.81 })
	void refusesAnotherShare(double share) {
		assertThatIllegalArgumentException().isThrownBy(() -> new History(model, audit, 1000, share));
	}

	@Test
	void isFullFromItsShareOn() {
		assertThat(history.isFull(List.of(new Message("user", "a".repeat(2249))))).isFalse();
		assertThat(history.isFull(List.of(new Message("user", "a".repeat(2250))))).isTrue();
		assertThat(history.fits(List.of(new Message("user", "a".repeat(2250))), "a".repeat(750))).isTrue();
		assertThat(history.fits(List.of(new Message("user", "a".repeat(2250))), "a".repeat(753))).isFalse();
	}

	@Test
	void dropsOldPreviewsFirstAndThenNeedsNoModel() {
		List<Message> messages = List.of(new Message("system", "rules"), new Message("user", "request"), asked("1"),
				found("1", "old ".repeat(400)), asked("2"), found("2", "new ".repeat(150)));

		History.Shortened shortened = history.shorten(UUID.randomUUID(), messages, new ReadItems(Map.of(), java.time.ZoneOffset.UTC),
				"request", "plan", false, ModelCallListener.NONE, RunBudgets.defaults());

		assertThat(shortened.enough()).isTrue();
		assertThat(shortened.messages()).hasSize(6);
		assertThat(shortened.messages().subList(0, 3)).isEqualTo(messages.subList(0, 3));
		assertThat(shortened.messages().get(3).content()).contains("\"label\":\"S1\"", "Hello").doesNotContain("old");
		assertThat(shortened.messages().get(5)).isEqualTo(messages.get(5));
		verifyNoInteractions(model);
		verify(audit).compaction(org.mockito.ArgumentMatchers.any(), anyInt(), anyInt(), eq(1), eq(false));
	}

}
