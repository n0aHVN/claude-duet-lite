package com.claudeduet.agent;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.WorkerBrief.FirstRead;
import com.claudeduet.agent.WorkerResult.Counts;
import com.claudeduet.agent.WorkerResult.Gap;
import com.claudeduet.agent.WorkerResult.Reason;
import com.claudeduet.agent.WorkerResult.Status;
import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.grounding.ReadItems;
import com.claudeduet.harness.AgentTools;
import com.claudeduet.llm.BudgetedCall;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelClient.Request;
import com.claudeduet.llm.ModelClient.Tool;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.ModelClient.ToolChoice;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.OutputValidator.Result;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolPolicy.Caller;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Carries out one brief: code runs the first reads, the model may ask for more, then it writes findings that code checks.
 * It sees nothing but the brief and what it read. Contract: specs/006-multi-agent/contracts/worker.md
 */
@Component
public class Worker {

	private static final String LIMIT = "LIMIT";

	private static final String REPEATED = "REPEATED";

	private static final String MAX_RESULTS = "max_results";

	/** The most items that one call of a tool gives. */
	private static final int MOST_OF_A_READ = 20;

	private static final int MAX_OPENED = 10;

	/** Characters of an opened email that the model sees. */
	private static final int SHOWN = 3000;

	private static final int MAX_STATEMENT = 300;

	private static final int MAX_SOURCES = 3;

	/** Characters of a token, on the safe side also for Vietnamese and JSON. */
	private static final int CHARACTERS = 3;

	/** No further day is listed when the list is longer than this, so that there is space for opened emails. */
	private static final int LONG_LIST = 15_000;

	/** The same for events: the findings have to fit into the smaller share of the Calendar Worker. */
	private static final int LONG_LIST_OF_EVENTS = 8_000;

	private static final Duration LISTING = Duration.ofSeconds(30);

	/** After this time only the findings are written, so that they are ready before nobody waits any more. */
	private static final Duration READING = Duration.ofSeconds(45);

	private static final Executor THREADS = Thread::startVirtualThread;

	record Findings(List<Finding> findings) {
	}

	private final ModelClient model;

	private final PromptTemplate step = PromptTemplate.load("worker-step", "v1");

	private final CheckedCall<Findings> findings;

	private final AgentTools agentTools;

	private final ToolExecutor tools;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	private final Duration longestRead;

	private final int readsPerStep;

	private final int maxOutputTokens;

	/** Its zone is the user's. */
	private final Clock clock;

	public Worker(ModelClient model, AgentTools agentTools, ToolExecutor tools, ModelCallRecorder recorder,
			AuditTrail audit, @Value("${app.mcp.timeout}") Duration longestRead,
			@Value("${app.agent.max-reads-per-step}") int readsPerStep,
			@Value("${app.agent.max-output-tokens}") int maxOutputTokens, @Value("${app.time-zone}") String zone) {
		PromptTemplate prompt = PromptTemplate.load("worker-findings", "v2");
		this.model = model;
		this.findings = new CheckedCall<>(model, prompt, new OutputValidator<>(prompt.schema(), Findings.class));
		this.agentTools = agentTools;
		this.tools = tools;
		this.recorder = recorder;
		this.audit = audit;
		this.longestRead = longestRead;
		this.readsPerStep = readsPerStep;
		this.maxOutputTokens = maxOutputTokens;
		this.clock = UserClock.of(zone);
	}

	/**
	 * A failure of the model, of the source or a limit is a result. Only what ends the whole run is thrown: the app is
	 * stopping, or a saved step does not fit this version.
	 * @param share the part of the budget of the run that belongs to this brief; it is closed at the end
	 */
	public WorkerResult run(UUID runId, WorkerBrief brief, RunBudget share) {
		WorkerResult result = new Execution(runId, brief, share).run();
		if (share.close()) {
			record(runId, brief, share, result);
		}
		return result;
	}

	/** The result of a worker that nobody waits for any more. Only for the one who closed its share. */
	public WorkerResult late(UUID runId, WorkerBrief brief, RunBudget share) {
		RunBudget.Used used = share.used();
		WorkerResult result = new WorkerResult(Status.FAILED, Reason.OUT_OF_TIME, List.of(), List.of(),
				new Counts(0, 0, 0, Map.of(), used.steps(), used.tokens(), used.costUsd()),
				new ReadItems(Map.of(), clock.getZone()));
		record(runId, brief, share, result);
		return result;
	}

	/** Numbers and fixed words only. The topic is a word of the user, so the record says only whether there was one. */
	private void record(UUID runId, WorkerBrief brief, RunBudget share, WorkerResult result) {
		Counts counts = result.counts();
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("from", brief.scope().from().toOffsetDateTime().toString());
		details.put("to", brief.scope().to().toOffsetDateTime().toString());
		details.put("has_topic", brief.scope().topic() != null);
		details.put("tools", brief.tools());
		details.put("max_steps", brief.budget().steps());
		details.put("max_tokens", brief.budget().tokens());
		details.put("max_cost_usd", brief.budget().costUsd());
		details.put("max_seconds", brief.budget().time().toSeconds());
		details.put("started_ms", share.startedAfter().toMillis());
		details.put("read", counts.read());
		details.put("opened", counts.opened());
		details.put("findings", counts.accepted());
		details.put("refused", counts.refused());
		details.put("steps", counts.steps());
		details.put("tokens", counts.tokens());
		details.put("cost_usd", counts.costUsd());
		audit.worker(runId, brief.worker().scope(), result.status().name(),
				(result.reason() != null) ? result.reason().name() : null, details, share.elapsed());
	}

	/** {@code said} describes it for the model. {@code refused} is null when it may run. */
	private record Read(String said, String tool, Map<String, Object> arguments, LocalDate day, ToolResult refused) {

		private boolean opensEmail() {
			return tool.equals(ToolDefinitions.GMAIL_GET);
		}

		private boolean isRepeated() {
			return refused != null && REPEATED.equals(refused.errorCode());
		}

	}

	/** One brief, with everything that was read for it. */
	private final class Execution {

		private final UUID runId;

		private final WorkerBrief brief;

		private final RunBudget share;

		private final ModelCallListener listener;

		private final ReadItems items = new ReadItems(Map.of(), clock.getZone());

		private final List<String> log = new ArrayList<>();

		private final Set<Gap> gaps = new LinkedHashSet<>();

		/** Reads that were asked for, to refuse them the second time. */
		private final Set<String> asked = new HashSet<>();

		private int repeated;

		/** Steps in a row whose reads worked or were repeated, but showed nothing that was not known. */
		private int withoutNews;

		private final boolean calendar;

		private Execution(UUID runId, WorkerBrief brief, RunBudget share) {
			this.runId = runId;
			this.brief = brief;
			this.share = share;
			this.listener = recorder.forRun(runId);
			this.calendar = brief.worker() == Caller.CALENDAR_WORKER;
		}

		private WorkerResult run() {
			List<Tool> list;
			try {
				list = agentTools.list(brief.worker());
			}
			catch (ConnectorException ex) {
				return failed(Reason.RETRIEVAL_FAILED);
			}
			if (!firstReads()) {
				return failed(Reason.RETRIEVAL_FAILED);
			}
			if (nothingRead() && brief.listsEverything()) {
				return end(Status.COMPLETED, null, List.of(), Map.of());
			}
			try {
				// A list shows all of an event, so without a gap there is nothing more to read in the calendar
				Reason limit = (calendar && gaps.isEmpty()) ? null : readMore(list);
				if (nothingRead()) {
					return (limit != null) ? failed(limit) : end(Status.COMPLETED, null, List.of(), Map.of());
				}
				CheckedCall.Outcome<Findings> written = findings.run(
						Map.of("now", now(), "task", brief.describe(), "items", shown(), "sources",
								calendar ? "Exactly 1 label." : "At most " + MAX_SOURCES + " labels."),
						this::errors, listener, share);
				return written.valid() ? checked(written.value().findings(), limit) : failed(Reason.INVALID_OUTPUT);
			}
			catch (ModelException ex) {
				return failed(limit(ex.getReason()).orElse(Reason.MODEL_FAILED));
			}
		}

		private boolean nothingRead() {
			return items.readLabels().isEmpty();
		}

		private String now() {
			return UserClock.describe(share.now(clock).truncatedTo(ChronoUnit.SECONDS), clock.getZone());
		}

		private String shown() {
			return items.view(SHOWN).toPrettyString();
		}

		private WorkerResult failed(Reason reason) {
			return end(Status.FAILED, reason, List.of(), Map.of());
		}

		private WorkerResult end(Status status, Reason reason, List<Checked> accepted,
				Map<FindingCheck.Refusal, Integer> refused) {
			RunBudget.Used used = share.used();
			return new WorkerResult(status, reason, accepted, List.copyOf(gaps), new Counts(items.readLabels().size(),
					items.openedEmails(), accepted.size(), refused, used.steps(), used.tokens(), used.costUsd()), items);
		}

		/** The form of the findings. Sources and quotes are checked later and get no second try. */
		private List<String> errors(Findings written) {
			List<String> errors = new ArrayList<>();
			for (int i = 0; i < written.findings().size(); i++) {
				Finding finding = written.findings().get(i);
				String place = "findings[" + i + "]";
				if (finding.statement().isBlank() || finding.statement().length() > MAX_STATEMENT
						|| finding.statement().strip().lines().count() > 1) {
					errors.add(place + ".statement must be one line of 1 to " + MAX_STATEMENT + " characters");
				}
				if (finding.sources().isEmpty() || finding.sources().size() > (calendar ? 1 : MAX_SOURCES)) {
					errors.add(place + ".source_labels must have "
							+ (calendar ? "exactly 1 label" : "1 to " + MAX_SOURCES + " labels"));
				}
			}
			return errors;
		}

		private WorkerResult checked(List<Finding> written, Reason limit) {
			FindingCheck.Result result = FindingCheck.check(written, items, calendar ? "C" : "E");
			List<Checked> accepted = result.accepted();
			if (accepted.size() > brief.maxFindings()) {
				accepted = List.copyOf(accepted.subList(0, brief.maxFindings()));
				gaps.add(new Gap(Gap.Kind.MORE_FINDINGS, null));
			}
			if (accepted.isEmpty() && (limit != null || !written.isEmpty())) {
				return end(Status.FAILED, (limit != null) ? limit : Reason.NO_EVIDENCE, accepted, result.refused());
			}
			if (calendar && brief.scope().topic() == null && accepted.stream().flatMap(one -> one.finding().sources().stream())
				.distinct().count() < items.count(SourceType.CALENDAR)) {
				gaps.add(new Gap(Gap.Kind.EVENTS_LEFT_OUT, null));
			}
			return end((limit != null) ? Status.LIMIT_REACHED : Status.COMPLETED, limit, accepted, result.refused());
		}

		/**
		 * Two at a time, so that a long list or a slow source leaves out the last days of the list. False when every read
		 * failed.
		 */
		private boolean firstReads() {
			List<FirstRead> reads = brief.input();
			boolean anyWorked = false;
			int next;
			for (int i = 0; i < reads.size(); i = next) {
				int left = calendar ? WorkerBrief.MAX_EVENTS - items.count(SourceType.CALENDAR) : Integer.MAX_VALUE;
				if (i > 0 && (left <= 0 || share.elapsed().compareTo(LISTING) > 0
						|| shown().length() / CHARACTERS > (calendar ? LONG_LIST_OF_EVENTS : LONG_LIST))) {
					reads.subList(i, reads.size()).forEach(day -> gaps.add(new Gap(Gap.Kind.DAY_NOT_READ, day.day())));
					break;
				}
				// Near the limit one after the other, because two days together could pass it
				next = Math.min(i + ((left >= 2 * MOST_OF_A_READ) ? 2 : 1), reads.size());
				List<Read> pair = reads.subList(i, next)
					.stream()
					.map(first -> new Read(first.tool() + " by the program" + ((first.day() != null) ? " for " + first.day() : ""),
							first.tool(), atMost(left, first.arguments()), first.day(), null))
					.toList();
				pair.forEach(read -> asked.add(key(read.tool(), read.arguments())));
				anyWorked |= carryOut(pair, null);
			}
			return anyWorked;
		}

		private static Map<String, Object> atMost(int left, Map<String, Object> arguments) {
			if (!(arguments.get(MAX_RESULTS) instanceof Number most) || most.intValue() <= left) {
				return arguments;
			}
			Map<String, Object> fewer = new LinkedHashMap<>(arguments);
			fewer.put(MAX_RESULTS, left);
			return fewer;
		}

		/** The limit that ended the reading, or null when the model needed no more. */
		private Reason readMore(List<Tool> list) {
			BudgetedCall turn = new BudgetedCall(model, step, listener, share, true);
			while (true) {
				if (share.elapsed().compareTo(READING) >= 0) {
					return Reason.OUT_OF_TIME;
				}
				Request next = new Request(step.render(Map.of("now", now(), "task", brief.describe(), "items", shown(), "log",
						log.isEmpty() ? "none" : String.join("\n", log))), "worker_step", null, list, ToolChoice.AUTO,
						maxOutputTokens);
				Optional<Reason> blocked = turn.blockedWithAnswer(next).flatMap(Execution::limit);
				if (blocked.isPresent()) {
					return blocked.get();
				}
				Reply reply;
				try {
					reply = turn.ask(next, answer -> new Result<>(null, List.of(), answer)).reply();
				}
				catch (ModelException ex) {
					Optional<Reason> limit = limit(ex.getReason());
					if (limit.isEmpty()) {
						throw ex;
					}
					return limit.get();
				}
				if (reply.toolCalls().isEmpty()) {
					return null;
				}
				List<Read> wanted = new ArrayList<>();
				for (ToolCall call : reply.toolCalls()) {
					wanted.add(check(call, wanted));
				}
				int before = items.news();
				boolean usable = carryOut(wanted, share.used().steps()) || wanted.stream().allMatch(Read::isRepeated);
				withoutNews = (items.news() > before) ? 0 : usable ? withoutNews + 1 : withoutNews;
				// Other words for the same search cost steps and bring nothing
				if (repeated >= 2 || withoutNews >= 2) {
					return null;
				}
			}
		}

		private static Optional<Reason> limit(ModelException.Reason reason) {
			return switch (reason) {
				case OUT_OF_TIME -> Optional.of(Reason.OUT_OF_TIME);
				case STEP_LIMIT -> Optional.of(Reason.STEP_LIMIT);
				case TOKEN_LIMIT -> Optional.of(Reason.TOKEN_LIMIT);
				case COST_LIMIT -> Optional.of(Reason.COST_LIMIT);
				default -> Optional.empty();
			};
		}

		private Read check(ToolCall call, List<Read> before) {
			if (before.size() >= readsPerStep) {
				return refused(call, Map.of(), "TOO_MANY_READS", "At most " + readsPerStep + " reads in one step");
			}
			Map<String, Object> arguments;
			try {
				arguments = new LinkedHashMap<>(AgentTools.arguments(call.arguments()));
			}
			catch (ConnectorException ex) {
				return refused(call, Map.of(), ex.getCode().name(), ex.getMessage());
			}
			if (!brief.tools().contains(call.name())) {
				// The executor refuses and records it
				return new Read(said(call), call.name(), arguments, null, null);
			}
			if (call.name().equals(ToolDefinitions.GMAIL_GET)) {
				Optional<String> id = items.emailId(String.valueOf(arguments.get(AgentTools.MESSAGE_ID)));
				if (id.isEmpty()) {
					return refused(call, arguments, Code.INVALID_ARGUMENTS.name(),
							"message_id must be the label of an email in the items, such as S1");
				}
				arguments = Map.of(AgentTools.MESSAGE_ID, id.get());
			}
			else if (!intoPeriod(arguments)) {
				return refused(call, arguments, Code.INVALID_ARGUMENTS.name(), "This is outside the period of the task");
			}
			if (asked.contains(key(call.name(), arguments))) {
				repeated++;
				return refused(call, arguments, REPEATED, "You already asked for this");
			}
			if (call.name().equals(ToolDefinitions.GMAIL_GET)) {
				long opened = items.openedEmails() + before.stream().filter(read -> read.opensEmail() && read.refused() == null).count();
				if (opened >= MAX_OPENED) {
					gaps.add(new Gap(Gap.Kind.MORE_TO_OPEN, null));
					return refused(call, arguments, LIMIT, "You may open at most " + MAX_OPENED + " emails");
				}
			}
			else {
				int left = canList() - before.stream().filter(read -> !read.opensEmail() && read.refused() == null)
					.mapToInt(read -> (read.arguments().get(MAX_RESULTS) instanceof Number most) ? most.intValue() : 0)
					.sum();
				if (left <= 0) {
					return refused(call, arguments, LIMIT, calendar ? "No more events can be listed"
							: "No more emails can be listed. Open those that you have");
				}
				if (!(arguments.get(MAX_RESULTS) instanceof Number most) || most.intValue() > left) {
					arguments.put(MAX_RESULTS, Math.min(left, 10));
				}
			}
			asked.add(key(call.name(), arguments));
			return new Read(said(call), call.name(), arguments, null, null);
		}

		/** How many more emails or events a list may bring. */
		private int canList() {
			if (calendar) {
				return WorkerBrief.MAX_EVENTS - items.count(SourceType.CALENDAR);
			}
			return (brief.scope().topic() != null) ? WorkerBrief.MAX_EMAILS - items.count(SourceType.GMAIL) : 0;
		}

		private static String said(ToolCall call) {
			return call.name() + " " + call.arguments();
		}

		private Read refused(ToolCall call, Map<String, Object> arguments, String code, String message) {
			return new Read(said(call), call.name(), arguments, null, ToolResult.refusal(code, message));
		}

		private static String key(String tool, Map<String, Object> arguments) {
			return tool + JsonMapper.shared().writeValueAsString(new TreeMap<>(arguments));
		}

		/** Cuts a search to the period of the brief. False when nothing is left. A wrong time is left to the tool. */
		private boolean intoPeriod(Map<String, Object> arguments) {
			OffsetDateTime from = brief.scope().from().toOffsetDateTime();
			OffsetDateTime to = brief.scope().to().toOffsetDateTime();
			try {
				if (arguments.get("from") instanceof String text && OffsetDateTime.parse(text).isAfter(from)) {
					from = OffsetDateTime.parse(text);
				}
				if (arguments.get("to") instanceof String text && OffsetDateTime.parse(text).isBefore(to)) {
					to = OffsetDateTime.parse(text);
				}
			}
			catch (DateTimeException ex) {
				return true;
			}
			arguments.put("from", from.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
			arguments.put("to", to.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
			return from.isBefore(to);
		}

		/** Runs the reads at the same time and takes the results in their order. False when none of them worked. */
		private boolean carryOut(List<Read> reads, Integer number) {
			List<CompletableFuture<ToolResult>> results = reads.stream()
				.map(read -> CompletableFuture.supplyAsync(() -> result(read, number), THREADS))
				.toList();
			boolean anyWorked = false;
			for (int i = 0; i < reads.size(); i++) {
				anyWorked |= take(reads.get(i), wait(results.get(i)));
			}
			return anyWorked;
		}

		private static ToolResult wait(CompletableFuture<ToolResult> result) {
			try {
				return result.join();
			}
			catch (CompletionException ex) {
				if (ex.getCause() instanceof Error error) {
					throw error;
				}
				throw (ex.getCause() instanceof RuntimeException cause) ? cause : ex;
			}
		}

		private ToolResult result(Read read, Integer number) {
			if (read.refused() != null) {
				return tools.refuse(runId, brief.worker(), read.tool(), read.arguments(), number, read.refused());
			}
			return share.inBranch(() -> share.hasTimeFor(longestRead)
					? tools.call(runId, brief.worker(), read.tool(), read.arguments(), number)
					: tools.refuse(runId, brief.worker(), read.tool(), read.arguments(), number,
							ToolResult.refusal(Reason.OUT_OF_TIME.name(), "There is no time left for this read")));
		}

		private boolean take(Read read, ToolResult result) {
			if (result.error()) {
				log.add(read.said() + ": " + result.errorCode() + ". " + result.content().path("message").asString());
				if (read.day() != null) {
					gaps.add(new Gap(Gap.Kind.DAY_NOT_READ, read.day()));
				}
				return false;
			}
			boolean more = result.content().path("more_available").asBoolean();
			log.add(read.said() + ": " + result.content().path("records").size() + " found" + (more ? ", and there are more" : ""));
			items.add(result.content(), read.opensEmail());
			if (more && read.day() != null) {
				gaps.add(new Gap(Gap.Kind.MORE_THAT_DAY, read.day()));
			}
			else if (more && !calendar) {
				gaps.add(new Gap(Gap.Kind.MORE_ABOUT_TOPIC, null));
			}
			return true;
		}

	}

}
