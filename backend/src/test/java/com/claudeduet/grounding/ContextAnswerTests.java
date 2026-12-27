package com.claudeduet.grounding;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.conversation.KnownItem;
import com.claudeduet.harness.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.Evidence;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContextAnswerTests {

	private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-26T09:00:00Z"),
			ZoneId.of("Asia/Ho_Chi_Minh"));

	private static final Instant READ = Instant.parse("2026-12-26T03:00:00Z");

	private static final UUID RUN = UUID.randomUUID();

	private static final KnownItem EMAIL = item(Evidence.email(UUID.randomUUID(), 3, "m1", READ,
			"Lan <lan@example.com>", null, Instant.parse("2026-12-25T01:30:00Z")));

	private static final KnownItem TRIP = item(Evidence.event(UUID.randomUUID(), 1, "e1", READ, "Trip",
			Instant.parse("2026-12-28T00:00:00Z"), Instant.parse("2026-12-30T00:00:00Z"), true));

	private final Deque<String> replies = new ArrayDeque<>();

	private final List<String> prompts = new ArrayList<>();

	private static KnownItem item(Evidence evidence) {
		return new KnownItem("S1", evidence, "S1");
	}

	private static String answer(String text, String id) {
		return "{\"status\":\"answered\",\"answer\":\"" + text + "\",\"source_ids\":[\"" + id + "\"]}";
	}

	private Optional<Outcome> run(KnownItem item, String... modelReplies) {
		replies.addAll(List.of(modelReplies));
		ModelCallRecorder recorder = mock(ModelCallRecorder.class);
		when(recorder.forRun(RUN)).thenReturn(ModelCallListener.NONE);
		return new ContextAnswer((messages, name, schema) -> {
			prompts.add(messages.get(1).content());
			return new Reply(replies.remove(), "test/model", 1, 1, null);
		}, recorder, CLOCK).run(RUN, List.of(item), "Who sent it?", "User: before", RunBudgets.defaults());
	}

	@Test
	void answersWithTheTimeOfReadingInTheSource() {
		Outcome outcome = run(EMAIL, answer("Lan sent it.", "gmail:m1")).orElseThrow();

		assertThat(outcome.stopReason()).isEqualTo("ANSWERED");
		assertThat(outcome.reply()).isEqualTo("Lan sent it.");
		assertThat(FoundEntries.sourceLine(outcome.evidence().getFirst(), Instant.now(), ZoneId.of("Asia/Ho_Chi_Minh")))
			.isEqualTo("Email from Lan <lan@example.com>, no subject, 2026-12-25 08:30 (read 2026-12-26 10:00)");
	}

	@Test
	void theNewRowKeepsEveryDetailAndTheTimeOfReading() {
		assertThat(run(EMAIL, answer("Lan", "gmail:m1")).orElseThrow().evidence()).singleElement()
			.satisfies(copy -> assertThat(copy.getKey()).isEqualTo(new Evidence.Key(RUN, 1)))
			.usingRecursiveComparison()
			.ignoringFields("key")
			.isEqualTo(EMAIL.evidence());
		assertThat(run(TRIP, answer("Until the 29th", "calendar:e1")).orElseThrow().evidence()).singleElement()
			.usingRecursiveComparison()
			.ignoringFields("key")
			.isEqualTo(TRIP.evidence());
	}

	@Test
	void tellsTheModelWhatIsMissingAndThatThereIsNoText() {
		run(EMAIL, answer("Lan", "gmail:m1"));

		assertThat(prompts.getFirst()).contains("<source>gmail</source>", "\"subject\" ]", "not read again",
				"2026-12-26 10:00", "User: before").doesNotContain("\"excerpt\"");
	}

	@Test
	void showsTheLastDayOfAnEventOfWholeDays() {
		run(TRIP, answer("Until the 29th", "calendar:e1"));

		assertThat(prompts.getFirst()).contains("\"start\" : \"2026-12-28 (Monday)\"", "\"end\" : \"2026-12-29 (Tuesday)\"");
	}

	@Test
	void givesNothingBackWhenTheDetailsAreNotEnough() {
		assertThat(run(EMAIL, "{\"status\":\"not_found\",\"answer\":\"none\",\"source_ids\":[]}")).isEmpty();
		assertThat(run(EMAIL, answer("Invented", "gmail:m9"), answer("Invented", "gmail:m9"))).isEmpty();
	}

}
