package com.claudeduet.orchestrator;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.claudeduet.agent.WorkerBrief;
import com.claudeduet.agent.WorkerBrief.Budget;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.agent.WorkerResult.Reason;
import com.claudeduet.agent.WorkerResult.Status;
import com.claudeduet.harness.ActiveRuns;
import com.claudeduet.harness.StepLog;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Request;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.mcp.AppStoppingException;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.orchestrator.ReviewOrchestrator.Results;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

class ReviewOrchestratorTests extends IntegrationTest {

	private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, ZoneId.of("Asia/Ho_Chi_Minh"));

	private static final WorkerBrief EMAILS = WorkerBrief.forEmails("Alpha", NOW.minusDays(7), NOW, "en");

	private static final WorkerBrief EVENTS = WorkerBrief.forEvents("Alpha", NOW, NOW.plusHours(8), "en");

	@Autowired
	private ReviewOrchestrator orchestrator;

	@Autowired
	private ActiveRuns active;

	@Autowired
	private RunBudgets budgets;

	@Autowired
	private RunRepository runs;

	@MockitoSpyBean
	private ModelClient client;

	private final AtomicInteger calls = new AtomicInteger();

	private volatile Consumer<Request> beforeCall;

	private UUID run;

	private Instant started;

	@BeforeEach
	void prepare() {
		calls.set(0);
		beforeCall = request -> {
		};
		doAnswer(call -> {
			beforeCall.accept(call.getArgument(0));
			calls.incrementAndGet();
			return call.callRealMethod();
		}).when(client).complete(any(Request.class));
		browser.signIn(FakeGoogle.ANNA);
		Run saved = runs.save(new Run(jdbc.queryForObject("SELECT id FROM app_user", UUID.class), "The secret request"));
		run = saved.getId();
		started = saved.getStartedAt();
		google.addMessage("m1", "Lan <lan@example.com>", "Alpha", NOW.minusHours(5).toInstant(), "The Alpha meeting moves to 15:00.");
		google.addEvent("e1", "Alpha review", NOW.plusHours(4).toOffsetDateTime(), NOW.plusHours(5).toOffsetDateTime(), Map.of());
		model.askFor("gmail_get_message {\"message_id\":\"S1\"}");
		model.answer("DONE", finding("Lan moves the meeting to 15:00", "{\"source_label\":\"S1\",\"quote\":\"moves to 15:00\"}"));
		model.forWorker(ToolDefinitions.GMAIL_SEARCH);
		model.answer(finding("The Alpha review is at 14:00", ""));
		model.forWorker(ToolDefinitions.CALENDAR_LIST);
	}

	private static String finding(String statement, String quote) {
		return "{\"findings\":[{\"quotes\":[" + quote + "],\"statement\":\"" + statement
				+ "\",\"source_labels\":[\"S1\"],\"uncertain\":false}]}";
	}

	private Results run(WorkerBrief emails, WorkerBrief events) {
		StepLog log = active.start(run).orElseThrow();
		try {
			RunBudget budget = budgets.start(log, started);
			budgets.allowReview(budget);
			Results results = orchestrator.runWorkers(run, emails, events, budget);
			assertThat(log.size()).as("every saved step was used or dropped").isZero();
			return results;
		}
		finally {
			active.end(run);
		}
	}

	private static WorkerBrief with(WorkerBrief brief, int tokens, Duration time) {
		return new WorkerBrief(brief.worker(), brief.goal(), brief.scope(), brief.input(), brief.tools(), brief.output(),
				new Budget(brief.budget().steps(), tokens, new BigDecimal("0.01"), time), brief.stopRule());
	}

	private static boolean isCalendar(Request request) {
		return request.messages().get(1).content().contains("Tools: calendar_list_events");
	}

	private static void await(CountDownLatch latch) {
		try {
			assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
		}
		catch (InterruptedException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private List<String> workers() {
		return jdbc.queryForList("SELECT name || ' ' || outcome || coalesce(' ' || error_code, '') FROM span WHERE type = 'WORKER' ORDER BY name",
				String.class);
	}

	@Test
	void bothSourcesAreReadAtTheSameTime() {
		// Opens only when both sources are being read; one after the other would fail
		CyclicBarrier both = new CyclicBarrier(2);
		AtomicInteger reads = new AtomicInteger();
		google.duringRead = () -> {
			if (reads.incrementAndGet() <= 2) {
				try {
					both.await(10, TimeUnit.SECONDS);
				}
				catch (Exception ex) {
					throw new IllegalStateException(ex);
				}
			}
		};

		Results results = run(EMAILS, EVENTS);

		assertThat(both.isBroken()).isFalse();
		assertThat(List.of(results.emails(), results.events())).extracting(WorkerResult::status)
			.containsExactly(Status.COMPLETED, Status.COMPLETED);
		assertThat(results.emails().findings().getFirst().label()).isEqualTo("E1");
		assertThat(results.events().findings().getFirst().label()).isEqualTo("C1");
		assertThat(workers()).containsExactly("calendar COMPLETED", "email COMPLETED");
	}

	@Test
	void noWorkerSeesTheOtherOneOrTheRequest() {
		run(EMAILS, EVENTS);

		assertThat(model.promptsOf(ToolDefinitions.GMAIL_SEARCH)).hasSize(3)
			.allSatisfy(prompt -> assertThat(prompt).contains("lan@example.com").doesNotContain("Alpha review", "calendar_", "secret request"));
		assertThat(model.promptsOf(ToolDefinitions.CALENDAR_LIST)).hasSize(1)
			.allSatisfy(prompt -> assertThat(prompt).contains("Alpha review").doesNotContain("lan@example.com", "moves to", "gmail", "secret request"));
	}

	@Test
	void aWorkerAtItsLimitDoesNotStopTheOther() {
		Results results = run(EMAILS, with(EVENTS, 1000, Duration.ofSeconds(60)));

		assertThat(results.emails().status()).isEqualTo(Status.COMPLETED);
		assertThat(results.events().reason()).isEqualTo(Reason.TOKEN_LIMIT);
	}

	@Test
	void nobodyWaitsForALateWorkerAndItsAnswerIsIgnored() throws InterruptedException {
		CountDownLatch release = new CountDownLatch(1);
		CountDownLatch answered = new CountDownLatch(1);
		beforeCall = request -> {
			if (isCalendar(request)) {
				await(release);
				answered.countDown();
			}
		};

		Results results = run(EMAILS, with(EVENTS, 20_000, Duration.ofSeconds(1)));
		release.countDown();
		await(answered);
		Thread.sleep(300);

		assertThat(results.emails().status()).isEqualTo(Status.COMPLETED);
		assertThat(results.events()).extracting(WorkerResult::status, WorkerResult::reason, result -> result.findings().size())
			.containsExactly(Status.FAILED, Reason.OUT_OF_TIME, 0);
		assertThat(workers()).containsExactly("calendar FAILED OUT_OF_TIME", "email COMPLETED");
		assertThat(jdbc.queryForList("SELECT step_key FROM run_step WHERE kind = 'MODEL'", String.class))
			.noneMatch(key -> key.startsWith("calendar:"));
	}

	@Test
	void anInterruptedReviewContinuesWithoutAskingAgain() {
		CountDownLatch calendarDone = new CountDownLatch(1);
		beforeCall = request -> {
			if (request.name().equals("worker_findings") && !isCalendar(request)) {
				await(calendarDone);
				throw mock(AppStoppingException.class);
			}
		};
		Thread.startVirtualThread(() -> {
			while (count("span") == 0 || workers().isEmpty()) {
				Thread.onSpinWait();
			}
			calendarDone.countDown();
		});

		assertThatExceptionOfType(AppStoppingException.class).isThrownBy(() -> run(EMAILS, EVENTS));

		assertThat(jdbc.queryForObject("SELECT status FROM run", String.class)).as("the run stays open").isNull();
		assertThat(calls).hasValue(3);
		beforeCall = request -> {
		};

		Results results = run(EMAILS, EVENTS);

		assertThat(calls).as("only the missing answer").hasValue(4);
		assertThat(results.emails().findings()).hasSize(1);
		assertThat(results.events().findings()).hasSize(1);
	}

}
