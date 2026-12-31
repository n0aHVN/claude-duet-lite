package com.claudeduet.watch;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

/** Anna is signed in and the watch has run since {@link #start}. Times are real, because a search ends now. */
abstract class WatchTest extends IntegrationTest {

	@Autowired
	protected EmailWatch watch;

	protected UUID anna;

	protected Instant now;

	protected Instant start;

	@BeforeEach
	void watchForAnHour() {
		browser.signIn(FakeGoogle.ANNA);
		anna = jdbc.queryForObject("SELECT id FROM app_user", UUID.class);
		now = Instant.now();
		start = now.minus(Duration.ofHours(1));
		watch.check(anna, start, true, false);
	}

	/** The watch has run and was then off since this time. */
	protected void lastCheck(Duration ago) {
		jdbc.update("UPDATE email_watch SET started_at = ?, checked_until = ?",
				java.sql.Timestamp.from(now.minus(ago).minus(Duration.ofHours(1))), java.sql.Timestamp.from(now.minus(ago)));
	}

	protected void mail(String id, String subject, Duration ago, String text) {
		google.addMessage(id, "Lan Tran <lan@example.com>", subject, now.minus(ago), text);
	}

	/** An email that {@link #high} fits to. */
	protected void urgentMail(String id, int minutesAgo) {
		mail(id, "Wombat " + id, Duration.ofMinutes(minutesAgo), "Please send the wombat plan before 17:00.");
	}

	protected void mail(String id, int minutesAgo) {
		mail(id, "News " + id, Duration.ofMinutes(minutesAgo), "The wombat plan is ready.");
	}

	protected static String item(String label, String quote, String reason, String priority) {
		return "{\"label\":\"%s\",\"quote\":\"%s\",\"reason\":\"%s\",\"uncertain\":false,\"suspicious\":false,\"priority\":\"%s\"}"
			.formatted(label, quote, reason, priority);
	}

	protected static String high(String label) {
		return item(label, "before 17:00", "Lan needs the plan today.", "high");
	}

	protected static String normal(String label) {
		return item(label, "plan is ready", "The plan is ready.", "normal");
	}

	protected static String low(String label) {
		return item(label, "none", "Only news.", "low");
	}

	protected static String ranked(String... items) {
		return Stream.of(items).collect(Collectors.joining(",", "{\"emails\":[", "]}"));
	}

	protected EmailWatch.Result check() {
		return watch.check(anna, Instant.now(), false, true);
	}

	protected EmailWatch.Result catchUp() {
		return watch.check(anna, Instant.now(), true, false);
	}

	/** Stop reasons and texts of the messages in the chat, oldest first. */
	protected List<String> messages() {
		return jdbc.queryForList("SELECT stop_reason || ' ' || reply FROM run WHERE schedule_key IS NOT NULL AND conversation_id IS NOT NULL"
				+ " ORDER BY finished_at", String.class);
	}

	/** The end of each run of the watch that is no message. */
	protected List<String> quietRuns() {
		return jdbc.queryForList("SELECT stop_reason FROM run WHERE schedule_key IS NOT NULL AND conversation_id IS NULL ORDER BY started_at",
				String.class);
	}

	/** Each email with its state. */
	protected List<String> list() {
		return jdbc.queryForList("SELECT gmail_message_id || ' ' || status FROM email_triage ORDER BY received_at, gmail_message_id",
				String.class);
	}

}
