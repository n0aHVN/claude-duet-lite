package com.claudeduet.harness;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.RunBudget.Limits;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Run.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DirectLookupTests {

	/** Friday, 16:00 in Vietnam. */
	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-25T09:00:00Z"),
			ZoneId.of("Asia/Ho_Chi_Minh"));

	private static final UUID RUN = UUID.randomUUID();

	private static final String ANSWER = answer("answered", "It is about the budget.", "gmail:m1");

	private static final String NOT_THERE = "{\"status\":\"not_found\",\"answer\":\"none\",\"source_ids\":[]}";

	private final Deque<String> replies = new ArrayDeque<>();

	private final List<List<Message>> prompts = new ArrayList<>();

	private final ToolExecutor tools = mock(ToolExecutor.class);

	private final ModelCallRecorder recorder = mock(ModelCallRecorder.class);

	private Duration limit = Duration.ofSeconds(140);

	@BeforeEach
	void noTrace() {
		when(recorder.forRun(RUN)).thenReturn(ModelCallListener.NONE);
		found(false, email("m1"));
	}

	private static String values(String keywords, String sender, String from, String to, int most) {
		return JsonMapper.shared()
			.writeValueAsString(Map.of("keywords", keywords, "sender", sender, "mailbox", "received", "from", from, "to", to,
					"unread_only", false, "max_results", most));
	}

	private static String anything(int most) {
		return values("none", "none", "none", "none", most);
	}

	private static String answer(String status, String text, String... ids) {
		return JsonMapper.shared()
			.writeValueAsString(Map.of("status", status, "answer", text, "source_ids", List.of(ids)));
	}

	private static String email(String id) {
		return """
				{"source_id":"gmail:%s","retrieved_at":"2026-12-25T09:00:00Z","excerpt":"Please check","metadata":{"sender":"Lan","subject":"Budget",
				"date":"2026-12-25T01:30:00Z"},"missing_fields":[]}""".formatted(id);
	}

	private void found(boolean more, String... records) {
		when(tools.call(any(), any(), any())).thenReturn(new ToolResult(false, JsonMapper.shared()
			.readTree("{\"status\":\"OK\",\"more_available\":" + more + ",\"records\":[" + String.join(",", records)
					+ "]}")));
	}

	private Outcome run(SourceType source, String... modelReplies) {
		replies.addAll(List.of(modelReplies));
		return new DirectLookup((messages, name, schema) -> {
			prompts.add(messages);
			return new Reply(replies.remove(), "test/model", 1, 1, null);
		}, tools, new ToolDefinitions(), recorder, Duration.ofSeconds(35), CLOCK).run(RUN, source, "my question",
				"User: before", new RunBudgets(3, 4, Duration.ofMillis(1), limit, Limits.DEFAULT).start());
	}

	private Map<String, Object> arguments(String tool) {
		ArgumentCaptor<Map<String, Object>> arguments = ArgumentCaptor.captor();
		verify(tools).call(eq(RUN), eq(tool), arguments.capture());
		return arguments.getValue();
	}

	@Test
	void answersFromOneSearchAndAddsTheSource() {
		Outcome outcome = run(SourceType.GMAIL, anything(1), ANSWER);

		assertThat(outcome.status()).isEqualTo(Status.COMPLETED);
		assertThat(outcome.stopReason()).isEqualTo("ANSWERED");
		assertThat(outcome.reply())
			.isEqualTo("It is about the budget.\n\nSources:\n- Email from Lan, \"Budget\", 2026-12-25 08:30");
		assertThat(outcome.evidence()).singleElement().satisfies(evidence -> {
			assertThat(evidence.getSourceId()).isEqualTo("gmail:m1");
			assertThat(evidence.getSentAt()).isEqualTo("2026-12-25T01:30:00Z");
		});
		assertThat(arguments("gmail_search_messages")).isEqualTo(Map.of("mailbox", "received", "from",
				"2026-12-18T16:00:00+07:00", "max_results", 1));
	}

	@Test
	void passesTheValuesOfTheModelOn() {
		run(SourceType.GMAIL, values("budget", "Lan", "2026-12-01T00:00:00+07:00", "2026-12-02T00:00:00+07:00", 5), ANSWER);

		assertThat(arguments("gmail_search_messages")).isEqualTo(Map.of("keywords", "budget", "sender", "Lan", "mailbox",
				"received", "from", "2026-12-01T00:00:00+07:00", "to", "2026-12-02T00:00:00+07:00", "max_results", 5));
	}

	@Test
	void searchesSentEmailWhenTheModelSaysSo() {
		run(SourceType.GMAIL, anything(1).replace("received", "sent"), ANSWER);

		assertThat(arguments("gmail_search_messages")).containsEntry("mailbox", "sent");
	}

	@Test
	void tellsTheModelNotToRepeatTheSenderAsAKeyword() {
		run(SourceType.GMAIL, anything(1), ANSWER);

		assertThat(prompts.getFirst().get(1).content()).contains("The name or address in sender is not a topic either");
	}

	@Test
	void readsTheNextSevenDaysOfTheCalendar() {
		found(false);

		Outcome outcome = run(SourceType.CALENDAR, values("ignored", "ignored", "none", "none", 20));

		assertThat(arguments("calendar_list_events")).isEqualTo(Map.of("from", "2026-12-25T16:00:00+07:00", "to",
				"2027-01-01T16:00:00+07:00", "max_results", 20));
		assertThat(outcome).isEqualTo(new Outcome(Status.COMPLETED, "NOT_FOUND",
				"I found no event from 2026-12-25 16:00 until 2027-01-01 16:00."));
	}

	@Test
	void tellsTheModelTheTimeTheConversationAndTheEntries() {
		run(SourceType.GMAIL, anything(1), ANSWER);

		assertThat(prompts).allSatisfy(messages -> assertThat(messages.get(1).content()).contains(
				"Friday 2026-12-25T16:00:00+07:00 (Asia/Ho_Chi_Minh)", "<source>gmail</source>", "User: before",
				"my question"));
		assertThat(prompts.getLast().get(1).content()).contains("from 2026-12-18 16:00 until now", "Please check",
				"gmail:m1");
	}

	@Test
	void saysThatThereAreMoreOnlyWhenTheUserDidNotLimitTheNumber() {
		found(true, IntStream.range(0, 20).mapToObj(i -> email("m" + i)).toArray(String[]::new));
		assertThat(run(SourceType.GMAIL, anything(20), ANSWER).reply())
			.endsWith("\nOnly the first 20 entries were read; there are more.");

		found(true, email("m1"));
		assertThat(run(SourceType.GMAIL, anything(1), ANSWER).reply()).doesNotContain("there are more");
	}

	@ParameterizedTest
	@ValueSource(strings = { "2026-12-24", "yesterday", "2026-12-24T00:00:00", "2027-01-01T00:00:00+07:00" })
	void correctsAWrongPeriodBeforeTheOnlyCall(String from) {
		Outcome outcome = run(SourceType.GMAIL, values("none", "none", from, "none", 1), anything(1), ANSWER);

		assertThat(outcome.stopReason()).isEqualTo("ANSWERED");
		assertThat(arguments("gmail_search_messages")).containsEntry("from", "2026-12-18T16:00:00+07:00");
	}

	@Test
	void readsNothingWhenTheValuesStayWrong() {
		String backwards = values("none", "none", "2026-12-25T00:00:00+07:00", "2026-12-24T00:00:00+07:00", 1);

		assertThat(run(SourceType.CALENDAR, backwards, anything(21))).isEqualTo(new Outcome(Status.FAILED,
				"INVALID_ARGUMENTS", "I could not turn this into a search. Please name a period, a person or a subject."));
		verify(tools, never()).call(any(), any(), any());
	}

	@Test
	void saysThatNothingWasFoundWithoutAskingTheModel() {
		found(false);

		assertThat(run(SourceType.GMAIL, anything(1))).isEqualTo(new Outcome(Status.COMPLETED, "NOT_FOUND",
				"I found no matching email from 2026-12-18 16:00 until now."));
	}

	@Test
	void saysThatTheEntriesHoldNoAnswer() {
		assertThat(run(SourceType.GMAIL, anything(20), NOT_THERE)).isEqualTo(new Outcome(Status.COMPLETED, "NOT_FOUND",
				"I read 1 email from 2026-12-18 16:00 until now, and it does not answer this."
						+ " I only see the beginning of each email."));
	}

	@Test
	void saysThatASourceCouldNotBeRead() {
		when(tools.call(any(), any(), any())).thenReturn(ToolResult.failure(new ConnectorException(
				Code.CONNECTOR_UNAVAILABLE, SourceType.GMAIL, "Gmail did not answer. Try again later")));

		assertThat(run(SourceType.GMAIL, anything(1))).isEqualTo(new Outcome(Status.FAILED, "RETRIEVAL_FAILED",
				"Gmail did not answer. Try again later. I did not guess an answer."));
	}

	@Test
	void correctsAnAnswerWithAnUnknownSource() {
		assertThat(run(SourceType.GMAIL, anything(1), answer("answered", "Invented", "gmail:m9"), ANSWER).reply())
			.startsWith("It is about the budget.");
		assertThat(prompts.getLast()).extracting(Message::content)
			.last()
			.asString()
			.contains("source_ids names an entry that was not given");
	}

	@Test
	void neverShowsAnAnswerWithoutValidSources() {
		Outcome outcome = run(SourceType.GMAIL, anything(1), answer("answered", "Invented", "gmail:m9"),
				answer("answered", "Invented"));

		assertThat(outcome.status()).isEqualTo(Status.FAILED);
		assertThat(outcome.stopReason()).isEqualTo("INSUFFICIENT_EVIDENCE");
		assertThat(outcome.reply()).doesNotContain("Invented");
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"status\":\"answered\",\"answer\":\"none\",\"source_ids\":[\"gmail:m1\"]}",
			"{\"status\":\"answered\",\"answer\":\" \",\"source_ids\":[\"gmail:m1\"]}",
			"{\"status\":\"not_found\",\"answer\":\"Maybe 10:00\",\"source_ids\":[]}" })
	void refusesAnAnswerThatContradictsItself(String wrong) {
		assertThat(run(SourceType.GMAIL, anything(1), wrong, wrong).stopReason()).isEqualTo("INSUFFICIENT_EVIDENCE");
	}

	@Test
	void refusesAnAnswerThatIsTooLong() {
		String tooLong = answer("answered", IntStream.range(0, 2001).mapToObj(i -> "x").collect(Collectors.joining()),
				"gmail:m1");

		assertThat(run(SourceType.GMAIL, anything(1), tooLong, tooLong).stopReason()).isEqualTo("INSUFFICIENT_EVIDENCE");
	}

	@Test
	void doesNotStartAReadThatCannotEndInTime() {
		limit = Duration.ofSeconds(30);

		assertThatExceptionOfType(ModelException.class).isThrownBy(() -> run(SourceType.GMAIL, anything(1)))
			.satisfies(ex -> assertThat(ex.getReason()).isEqualTo(Reason.OUT_OF_TIME));
		verify(tools, never()).call(any(), any(), any());
	}

}
