package com.claudeduet.watch;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.claudeduet.support.FakeGoogle.Failure;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** The message about the emails that are not urgent. */
class HourlyUpdateTests extends WatchTest {

	@Autowired
	private HourlyUpdate hourly;

	private void update(String due) {
		hourly.update(anna, due, Instant.now(), () -> false);
	}

	private static String written(int count) {
		return IntStream.rangeClosed(1, count)
			.mapToObj(i -> "{\"label\":\"E%d\",\"text\":\"Text %d.\"}".formatted(i, i))
			.collect(Collectors.joining(",", "{\"emails\":[", "]}"));
	}

	/** One low email that is older than one normal one, both ranked. */
	private void twoEmails() {
		mail("m1", 20);
		mail("m2", 10);
		model.answer(ranked(low("E1"), normal("E2")));
		check();
	}

	@Test
	void writesNormalBeforeLowBeforeNotClassified() {
		twoEmails();
		mail("m3", 0);
		model.ranking = email -> "{}";
		for (int i = 0; i < 3; i++) {
			check();
		}
		model.answer(written(2));

		update("12:00");

		assertThat(messages().getLast()).isEqualTo("""
				HOURLY_UPDATE 3 new emails since the last update.
				- Lan Tran, "News m2": Text 1. [1]
				Low priority
				- Lan Tran, "News m1": Text 2. [2]
				Not classified
				- Lan Tran, "News m3" [3]""");
		assertThat(list()).containsExactly("m1 DONE", "m2 DONE", "m3 DONE");
		assertThat(jdbc.queryForList("SELECT source_id FROM evidence ORDER BY position", String.class)).containsExactly("gmail:m2",
				"gmail:m1", "gmail:m3");
		assertThat(jdbc.queryForObject("SELECT reason FROM route_decision WHERE workflow = 'email-digest'", String.class))
			.isEqualTo("Started by the timer");
		assertThat(model.prompt(model.requests.size() - 1)).contains("<language>English</language>", "The wombat plan is ready.")
			.doesNotContain("gmail:", "News m3");
	}

	@Test
	void anHourWithoutNewEmailIsQuiet() {
		update("12:00");

		assertThat(count("run")).isZero();
		assertThat(model.requests).isEmpty();
	}

	@Test
	void anUrgentEmailIsNotRepeated() {
		urgentMail("m1", 20);
		mail("m2", 10);
		model.answer(ranked(high("E1"), low("E2")), written(1));
		check();

		update("12:00");

		assertThat(messages()).hasSize(2).last().asString().contains("1 new email since", "Low priority").doesNotContain("Wombat m1");
	}

	@Test
	void theSameHourTwiceIsOneMessage() {
		twoEmails();
		model.answer(written(2));
		update("12:00");
		mail("m3", 0);
		model.answer(ranked(normal("E1")));
		check();

		update("12:00");

		assertThat(messages()).hasSize(1);
		assertThat(list()).contains("m3 WAITING");
	}

	@Test
	void waitsForADueCatchUp() {
		twoEmails();

		hourly.update(anna, "12:00", Instant.now(), () -> true);

		assertThat(messages()).isEmpty();
		assertThat(list()).containsExactly("m1 WAITING", "m2 WAITING");
	}

	@Test
	void onlyTheFirstTwentyGetAText() {
		IntStream.rangeClosed(1, 23).forEach(i -> mail("m" + (100 + i), 50 - i));
		model.ranking = email -> low(email.path("label").asString());
		while (check() == EmailWatch.Result.MORE) {
			// The next part
		}
		model.answer(written(20));

		update("12:00");

		assertThat(messages()).singleElement().asString().startsWith("HOURLY_UPDATE 23 new emails").contains("Text 20. [20]",
				"\"News m121\" [21]", "\"News m123\" [23]");
	}

	@Test
	void aModelThatFailsLeavesAList() {
		twoEmails();
		model.status = 500;

		update("12:00");

		assertThat(messages()).singleElement().asString().contains("\"News m2\" [1]", "\"News m1\" [2]");
		assertThat(jdbc.queryForObject("SELECT status FROM run WHERE stop_reason = 'HOURLY_UPDATE'", String.class)).isEqualTo("PARTIAL");
		assertThat(list()).containsExactly("m1 DONE", "m2 DONE");
	}

	@Test
	void aWrongLabelIsCorrectedOnce() {
		twoEmails();
		model.answer(written(3), written(2));
		update("12:00");
		assertThat(messages().getLast()).contains("Text 1.");

		mail("m3", 0);
		model.answer(ranked(normal("E1")), written(2), written(2));
		check();
		update("13:00");
		assertThat(messages().getLast()).contains("\"News m3\" [1]").doesNotContain("Text");
	}

	@Test
	void theNextHourHasTheEmailsWhenGmailFails() {
		twoEmails();
		for (int i = 0; i < 3; i++) {
			google.readFailures.add(new Failure(503, "backendError", null));
		}
		update("12:00");

		assertThat(messages()).singleElement().asString().startsWith("WATCH_NOTICE I cannot read Gmail");
		assertThat(quietRuns()).contains("RETRIEVAL_FAILED");
		assertThat(list()).containsExactly("m1 WAITING", "m2 WAITING");

		model.answer(written(2));
		update("13:00");
		assertThat(messages()).hasSize(2).last().asString().startsWith("HOURLY_UPDATE 2 new emails");
	}

	@Test
	void aCheckAndAnHourlyMessageNeverOverlap() {
		twoEmails();
		AtomicBoolean checking = new AtomicBoolean();
		AtomicBoolean overlapped = new AtomicBoolean();
		CompletableFuture<?>[] update = new CompletableFuture<?>[1];
		google.duringRead = () -> {
			if (update[0] == null) {
				checking.set(true);
				update[0] = CompletableFuture.runAsync(() -> hourly.update(UUID.randomUUID(), "12:00", Instant.now(), () -> {
					overlapped.set(checking.get());
					return true;
				}));
				sleep(Duration.ofMillis(300));
			}
		};
		check();
		checking.set(false);
		update[0].join();

		assertThat(overlapped).isFalse();
	}

	private static void sleep(Duration time) {
		try {
			Thread.sleep(time);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
