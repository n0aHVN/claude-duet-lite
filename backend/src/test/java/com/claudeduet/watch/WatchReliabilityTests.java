package com.claudeduet.watch;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import com.claudeduet.connectors.gmail.KeptEmails;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.EmailWatchStateRepository;
import com.claudeduet.persistence.EvidencePassageRepository;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.FoundEmailRepository;
import com.claudeduet.persistence.RouteDecisionRepository;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.skills.SkillService;
import com.claudeduet.support.FakeGoogle.Failure;
import com.claudeduet.workflows.EmailPriorities;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** Every email is reported once, and the user hears about a failure once. */
@ExtendWith(OutputCaptureExtension.class)
class WatchReliabilityTests extends WatchTest {

	/** The app ends here. */
	private static final class Stop extends Error {

	}

	@Autowired
	private HourlyUpdate hourly;

	@Autowired
	private ApplicationContext context;

	private int steps;

	private int stopBefore;

	/** The bean, which stops the app before the step {@link #stopBefore}. A step is every access that can change something. */
	private <T> T stopping(Class<T> type) {
		T bean = context.getBean(type);
		return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, (proxy, method, args) -> {
			if (!method.getName().matches("(find|exists).*") && ++steps == stopBefore) {
				throw new Stop();
			}
			try {
				return method.invoke(bean, args);
			}
			catch (InvocationTargetException ex) {
				throw ex.getCause();
			}
		}));
	}

	private void checkAndUpdateWithAStop() {
		RunRepository runs = stopping(RunRepository.class);
		FoundEmailRepository found = stopping(FoundEmailRepository.class);
		EmailWatchStateRepository states = stopping(EmailWatchStateRepository.class);
		TransactionTemplate transaction = context.getBean(TransactionTemplate.class);
		AppMessages messages = new AppMessages(runs, stopping(RouteDecisionRepository.class), stopping(EvidenceRepository.class),
				stopping(EvidencePassageRepository.class), stopping(ConversationRepository.class), found, states, transaction);
		ToolExecutor tools = context.getBean(ToolExecutor.class);
		KeptEmails kept = context.getBean(KeptEmails.class);
		ModelCallRecorder recorder = context.getBean(ModelCallRecorder.class);
		RunBudgets budgets = context.getBean(RunBudgets.class);
		EmailWatch stopped = new EmailWatch(messages, tools, context.getBean(EmailPriorities.class), kept,
				context.getBean(SkillService.class), recorder, budgets, found, states, transaction, Duration.ofMillis(1), "UTC");
		stopped.check(anna, Instant.now(), false, false);
		new HourlyUpdate(messages, stopped, context.getBean(UpdateWriter.class), tools, kept, found, recorder, budgets, "UTC")
			.update(anna, "12:00", Instant.now(), () -> false);
	}

	private void update(String due) {
		hourly.update(anna, due, Instant.now(), () -> false);
	}

	private void gmailFails() {
		for (int i = 0; i < 3; i++) {
			google.readFailures.add(new Failure(503, "backendError", null));
		}
	}

	@Test
	void aStopAtAnyStepLosesAndRepeatsNothing() {
		IntStream.rangeClosed(1, 5).forEach(i -> urgentMail("u" + i, 2 * i));
		IntStream.rangeClosed(1, 15).forEach(i -> mail("n" + i, 2 * i + 11));
		model.ranking = email -> email.path("subject").asString().startsWith("Wombat") ? high(email.path("label").asString())
				: normal(email.path("label").asString());
		model.writing = email -> "{\"label\":\"%s\",\"text\":\"News.\"}".formatted(email.path("label").asString());

		boolean stopped = true;
		for (stopBefore = 1; stopped; stopBefore++) {
			jdbc.execute("TRUNCATE run, email, email_triage, email_watch, conversation CASCADE");
			jdbc.update("INSERT INTO email_watch (user_id, started_at, checked_until) VALUES (?, ?, ?)", anna,
					java.sql.Timestamp.from(start), java.sql.Timestamp.from(start));
			steps = 0;
			stopped = false;
			try {
				checkAndUpdateWithAStop();
			}
			catch (Stop ex) {
				stopped = true;
			}
			check();
			update("13:00");

			assertThat(jdbc.queryForList("""
					SELECT r.stop_reason || ' ' || count(*) || ' ' || count(DISTINCT e.source_id) FROM evidence e JOIN run r ON r.id = e.run_id
					GROUP BY r.stop_reason ORDER BY 1""", String.class))
				.as("stop before step %d", stopBefore)
				.containsExactly("HOURLY_UPDATE 15 15", "URGENT_EMAIL 5 5");
			assertThat(messages()).as("stop before step %d", stopBefore).hasSize(2);
			assertThat(jdbc.queryForObject("SELECT count(*) FROM email_triage WHERE status <> 'DONE'", Integer.class)).isZero();
			assertThat(jdbc.queryForObject("SELECT count(*) FROM run WHERE status IS NULL AND schedule_key NOT LIKE '%12:00'",
					Integer.class))
				.isZero();
		}
		assertThat(steps).isGreaterThan(20);
	}

	@Test
	void anEmailThatCannotBeJudgedAfterACatchUpIsNamed() {
		lastCheck(Duration.ofHours(2));
		mail("m1", 30);
		model.status = 500;

		catchUp();
		check();
		assertThat(messages()).singleElement().asString().startsWith("WATCH_NOTICE I cannot judge new email");
		check();
		check();

		assertThat(messages()).hasSize(2)
			.last()
			.asString()
			.startsWith("WATCH_NOTICE I could not judge these emails")
			.contains("\"News m1\" [1]");
		assertThat(list()).containsExactly("m1 DONE");
	}

	@Test
	void aLastingFailureIsSaidOnceUntilItWorkedAgain() {
		gmailFails();
		check();
		gmailFails();
		check();
		assertThat(messages()).singleElement().asString().contains("I cannot read Gmail");

		check();
		gmailFails();
		check();
		assertThat(messages()).hasSize(2);
	}

	@Test
	void aFailingModelIsSaidOnceUntilItWorkedAgain() {
		model.status = 500;
		mail("m1", 0);
		check();
		check();
		assertThat(messages()).singleElement().asString().contains("I cannot judge new email");
		assertThat(quietRuns()).containsExactly("MODEL_FAILED", "MODEL_FAILED");

		model.status = 200;
		model.ranking = email -> low(email.path("label").asString());
		check();
		model.status = 500;
		mail("m2", 0);
		check();
		assertThat(messages()).hasSize(2);
	}

	@Test
	void aMissingPermissionSaysWhatToDo() {
		google.readFailures.add(new Failure(403, "insufficientPermissions", null));

		check();

		assertThat(messages()).singleElement().asString().contains("connect Google again");
	}

	@Test
	void reportedEmailsLeaveTheListAfterADay() {
		mail("m1", 10);
		model.answer(ranked(normal("E1")));
		check();
		model.status = 500;
		update("12:00");
		check();
		assertThat(list()).containsExactly("m1 DONE");

		jdbc.update("UPDATE email_triage SET done_at = done_at - interval '25 hours'");
		check();
		assertThat(list()).isEmpty();
	}

	@Test
	void listRecordsAndLogHoldNoContent(CapturedOutput output) {
		urgentMail("m1", 20);
		mail("m2", 10);
		model.ranking = email -> email.path("subject").asString().startsWith("Wombat") ? high(email.path("label").asString())
				: low(email.path("label").asString());
		model.answer("wrong", "wrong again");
		check();
		update("12:00");
		gmailFails();
		check();

		assertThat(messages()).hasSize(3);
		for (String table : List.of("email_triage", "email_watch", "span", "route_decision", "run_step")) {
			assertThat(jdbc.queryForList("SELECT t::text FROM " + table + " t", String.class).toString().toLowerCase()).as(table)
				.doesNotContain("wombat", "lan@example.com", "news");
		}
		assertThat(output.getAll().toLowerCase()).doesNotContain("wombat", "lan@example.com", "news m");
	}

}
