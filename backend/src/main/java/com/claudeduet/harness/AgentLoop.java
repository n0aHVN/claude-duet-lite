package com.claudeduet.harness;

import java.time.Clock;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.KnownItem;
import com.claudeduet.grounding.CompletionCheck;
import com.claudeduet.grounding.CompletionCheck.Claim;
import com.claudeduet.grounding.CompletionCheck.Found;
import com.claudeduet.grounding.CompletionCheck.Verdict;
import com.claudeduet.grounding.ReadItems;
import com.claudeduet.grounding.ReadItems.Added;
import com.claudeduet.harness.History.Shortened;
import com.claudeduet.harness.Planner.Plan;
import com.claudeduet.harness.Planner.ReadEnd;
import com.claudeduet.llm.BudgetedCall;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelClient.Message;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelClient.Request;
import com.claudeduet.llm.ModelClient.Tool;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.ModelClient.ToolChoice;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.ModelException.Reason;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.OutputValidator.Result;
import com.claudeduet.llm.OutputValidator.Step;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import com.claudeduet.mcp.ToolDefinitions.Definition;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.observability.AuditTrail;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.persistence.EvidencePassage;
import com.claudeduet.persistence.ProgressFile;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.skills.SkillService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Answers a question that needs several reads. The model proposes the next reads, code checks and runs them, until the
 * model needs no more or code stops it. The answer counts only when it names items that were read. Everything here only
 * reads. Contract: specs/003-harness-agent/contracts/agent-loop.md
 */
@Component
public class AgentLoop {

	private static final String NONE = "none";

	private static final int MAX_ANSWER = 2000;

	private static final int MAX_QUESTION = 500;

	/** Sources that code lists when no answer was possible any more. */
	private static final int MAX_LISTED = 10;

	private static final String FINISHED = "FINISHED";

	private static final Set<Reason> LIMITS = EnumSet.of(Reason.OUT_OF_TIME, Reason.STEP_LIMIT, Reason.TOKEN_LIMIT,
			Reason.COST_LIMIT);

	private static final Executor THREADS = Thread::startVirtualThread;

	/** What the model wrote at the end, after the checks. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Answer(List<Quote> quotes, String status, String answer, List<String> sourceLabels, String question) {

		/** Words that the model copied from an opened email. */
		@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
		record Quote(String sourceLabel, String quote) {
		}


		private boolean hasFindings() {
			return status.equals("answered") || status.equals("partial");
		}

		private Claim claim() {
			return switch (status) {
				case "answered" -> Claim.ANSWERED;
				case "partial" -> Claim.PARTIAL;
				default -> Claim.NOT_FOUND;
			};
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Answer[" + status + "]";
		}

	}

	private final ModelClient model;

	private final PromptTemplate step = PromptTemplate.load("agent-step", "v3");

	private final CheckedCall<Answer> finalAnswer;

	private final AgentTools agentTools;

	private final ToolExecutor tools;

	private final ToolDefinitions definitions;

	private final ModelCallRecorder recorder;

	private final AuditTrail audit;

	private final SkillService skills;

	private final Planner planner;

	private final History history;

	private final ProgressFile progress;

	private final Duration longestRead;

	private final int readsPerStep;

	private final int maxOutputTokens;

	/** Its zone is the user's. */
	private final Clock clock;

	@Autowired
	public AgentLoop(ModelClient model, AgentTools agentTools, ToolExecutor tools, ToolDefinitions definitions,
			ModelCallRecorder recorder, AuditTrail audit, SkillService skills, Planner planner, History history,
			ProgressFile progress, @Value("${app.mcp.timeout}") Duration longestRead,
			@Value("${app.agent.max-reads-per-step}") int readsPerStep,
			@Value("${app.agent.max-output-tokens}") int maxOutputTokens, @Value("${app.time-zone}") String zone) {
		this(model, agentTools, tools, definitions, recorder, audit, skills, planner, history, progress, longestRead,
				readsPerStep, maxOutputTokens, UserClock.of(zone));
	}

	AgentLoop(ModelClient model, AgentTools agentTools, ToolExecutor tools, ToolDefinitions definitions,
			ModelCallRecorder recorder, AuditTrail audit, SkillService skills, Planner planner, History history,
			ProgressFile progress, Duration longestRead, int readsPerStep, int maxOutputTokens, Clock clock) {
		PromptTemplate answer = PromptTemplate.load("agent-answer", "v2");
		this.model = model;
		this.finalAnswer = new CheckedCall<>(model, answer, new OutputValidator<>(answer.schema(), Answer.class));
		this.agentTools = agentTools;
		this.tools = tools;
		this.definitions = definitions;
		this.recorder = recorder;
		this.audit = audit;
		this.skills = skills;
		this.planner = planner;
		this.history = history;
		this.progress = progress;
		this.longestRead = longestRead;
		this.readsPerStep = readsPerStep;
		this.maxOutputTokens = maxOutputTokens;
		this.clock = clock;
	}

	/**
	 * The run must still be open.
	 * @param context the conversation that the request belongs to, or {@link ConversationContext#NEW}
	 * @param meant the items of that conversation that the request is about
	 * @throws ModelException when the model fails; a limit of the run is no failure
	 */
	public Outcome run(UUID runId, String request, ConversationContext context, List<KnownItem> meant, RunBudget budget) {
		long start = System.nanoTime();
		String exit = Outcome.INTERNAL_ERROR;
		try {
			Outcome outcome = new Execution(runId, request, context, budget).run(meant);
			exit = (outcome.status() == Status.LIMIT_REACHED || outcome.status() == Status.WAITING_APPROVAL
					|| outcome.stopReason().equals(Outcome.HANDED_OVER)
					|| outcome.stopReason().equals(Outcome.NO_DECISION)) ? outcome.stopReason() : FINISHED;
			return outcome;
		}
		catch (ModelException ex) {
			exit = ex.getReason().name();
			throw ex;
		}
		finally {
			audit.exit(runId, exit, budget.used(), Duration.ofNanos(System.nanoTime() - start));
		}
	}

	/** One read that the model asked for. {@code refused} is null when it may run. */
	private record Read(ToolCall call, Map<String, Object> arguments, ToolResult refused, Runnable foundSomethingNew) {

		private boolean opensEmail() {
			return call.name().equals(ToolDefinitions.GMAIL_GET);
		}

	}

	/** One run, with everything that it has read. */
	private final class Execution {

		private final UUID runId;

		private final String request;

		private final ConversationContext context;

		private final RunBudget budget;

		private final ModelCallListener listener;

		private final ReadItems items;

		private final RepeatCheck repeats = new RepeatCheck();

		private final Set<SourceType> readable = EnumSet.noneOf(SourceType.class);

		/** Why a source could not be read, by source. */
		private final Map<SourceType, String> failures = new LinkedHashMap<>();

		private final List<Message> messages = new ArrayList<>();

		private List<Tool> list = List.of();

		private Plan plan;

		/** How the reads of the current step ended. */
		private final List<ReadEnd> ends = new ArrayList<>();

		/** A result was left out because the history had no space for it. */
		private boolean noSpace;

		/** The model could not make the history short enough, so it is not asked again. */
		private boolean cannotShorten;

		private int reads;

		/** The model gets one correction for an answer that is neither a read nor the end. */
		private boolean corrected;

		/** An email that the agent wanted to open does not exist any more. */
		private boolean gone;

		/** The model asked for an action that needs approval. It did not run. */
		private boolean needsApproval;

		private Execution(UUID runId, String request, ConversationContext context, RunBudget budget) {
			this.runId = runId;
			this.request = request;
			this.context = context;
			this.budget = budget;
			this.listener = recorder.forRun(runId);
			this.items = new ReadItems(context.items().stream().collect(Collectors.toMap(KnownItem::label,
					KnownItem::evidence, (one, other) -> one, LinkedHashMap::new)), clock.getZone());
		}

		private Outcome run(List<KnownItem> meant) {
			try {
				list = agentTools.list();
			}
			catch (ConnectorException ex) {
				return new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED, ex.getMessage() + ". I did not guess an answer.");
			}
			String procedure = skills.procedureFor(runId, request, listener, budget).orElse(NONE);
			String meantItems = meant.isEmpty() ? NONE : meant.stream().map(KnownItem::line).collect(Collectors.joining("\n"));
			try {
				plan = planner.first(request, procedure, meantItems,
						meant.stream().anyMatch(item -> items.emailId(item.label()).isPresent()), listener, budget);
			}
			catch (ModelException ex) {
				if (LIMITS.contains(ex.getReason())) {
					return stop(ex.getReason().name());
				}
				throw ex;
			}
			planned();
			messages.addAll(step.render(Map.of("now",
					UserClock.describe(budget.now(clock).truncatedTo(ChronoUnit.SECONDS), clock.getZone()), "procedure", procedure,
					"plan", plan.describe(), "earlier_messages", context.messagesWithItems(), "meant_items", meantItems, "request",
					request)));
			BudgetedCall turn = new BudgetedCall(model, step, listener, budget, true);
			while (true) {
				try {
					if (reads > 0) {
						planAgain(procedure, meantItems);
						shorten();
					}
				}
				catch (ModelException ex) {
					if (LIMITS.contains(ex.getReason())) {
						return stop(ex.getReason().name());
					}
					throw ex;
				}
				Request next = new Request(messages, "agent_step", null, list, ToolChoice.AUTO, maxOutputTokens);
				Optional<Reason> limit = turn.blockedWithAnswer(next);
				if (limit.isPresent()) {
					return stop(limit.get().name());
				}
				CheckedCall.Attempt<Reply> attempt;
				try {
					attempt = turn.ask(next, this::decision);
				}
				catch (ModelException ex) {
					if (LIMITS.contains(ex.getReason())) {
						return stop(ex.getReason().name());
					}
					throw ex;
				}
				Reply reply = attempt.reply();
				if (!attempt.validation().valid()) {
					if (corrected) {
						return new Outcome(Status.FAILED, Outcome.NO_DECISION,
								"I could not decide how to look for this. Please say it in another way.");
					}
					corrected = true;
					messages.add(new Message("user", attempt.validation().errors().getFirst()));
				}
				else if (reply.toolCalls().isEmpty()) {
					// Only the answer in the checked form counts, so this text is not used.
					messages.add(new Message("assistant", reply.content()));
					return finish();
				}
				else if (!read(reply)) {
					return stop(Outcome.NO_PROGRESS);
				}
				else if (needsApproval) {
					return new Outcome(Status.WAITING_APPROVAL, Outcome.APPROVAL_REQUIRED,
							"This needs your approval first. Nothing was changed.");
				}
			}
		}

		private void planned() {
			audit.plan(runId, plan.plans(), plan.steps().stream().map(step -> step.action() + " " + step.status()).toList());
			saveProgress();
		}

		private void saveProgress() {
			progress.write(runId, plan.steps()
				.stream()
				.map(step -> new ProgressFile.Step(step.id(), step.action().name(), step.doneWhen().name(), step.status().name()))
				.toList(), items.ids(), budget.used().steps(), budget.used().tokens());
		}

		private void planAgain(String procedure, String meantItems) {
			if (planner.again(plan, request, procedure, meantItems, listener, budget)) {
				planned();
				messages.add(new Message("user", "A step of the plan failed. The program planned again:\n" + plan.describe()));
			}
		}

		private void shorten() {
			if (cannotShorten || !(noSpace || history.isFull(messages))) {
				return;
			}
			Shortened shortened = history.shorten(runId, messages, items, request, plan.describe(), noSpace, listener, budget);
			messages.clear();
			messages.addAll(shortened.messages());
			cannotShorten = !shortened.enough();
			noSpace = false;
		}

		/** An earlier reply is no evidence, so the first answer without any read is sent back. */
		private Result<Reply> decision(Reply reply) {
			if (reads == 0 && !corrected && reply.toolCalls().isEmpty() && !reply.content().isBlank()) {
				return new Result<>(Step.RULES, List.of("You have not read anything yet. Ask for the reads that the request needs."
						+ " Write DONE again only when no read can help."), null);
			}
			return (reply.toolCalls().isEmpty() && reply.content().isBlank())
					? new Result<>(Step.RULES, List.of("You asked for no read and wrote nothing. Ask for a read, or write DONE."),
							null)
					: new Result<>(null, List.of(), reply);
		}

		/** Runs what the model asked for and adds the results. False when it goes in circles; then nothing runs. */
		private boolean read(Reply reply) {
			int number = budget.used().steps();
			List<Read> asked = new ArrayList<>();
			for (ToolCall call : reply.toolCalls()) {
				Read read = check(call, asked.size());
				if (read == null) {
					return false;
				}
				asked.add(read);
			}
			messages.add(Message.asking(reply));
			List<CompletableFuture<ToolResult>> results = asked.stream()
				.map(read -> CompletableFuture.supplyAsync(() -> result(read, number), THREADS))
				.toList();
			for (int i = 0; i < asked.size(); i++) {
				Read read = asked.get(i);
				messages.add(Message.result(read.call().id(), take(read, wait(results.get(i)))));
			}
			plan.after(ends);
			ends.clear();
			saveProgress();
			return true;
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

		/** Null when the read is a repetition. */
		private Read check(ToolCall call, int position) {
			if (position >= readsPerStep) {
				return new Read(call, Map.of(), ToolResult.refusal("TOO_MANY_READS",
						"At most " + readsPerStep + " reads in one step. Ask again for this one if you still need it"), null);
			}
			Map<String, Object> arguments;
			try {
				arguments = AgentTools.arguments(call.arguments());
			}
			catch (ConnectorException ex) {
				return new Read(call, Map.of(), ToolResult.failure(ex), null);
			}
			if (call.name().equals(ToolDefinitions.GMAIL_GET)) {
				Optional<String> id = items.emailId(String.valueOf(arguments.get(AgentTools.MESSAGE_ID)));
				if (id.isEmpty()) {
					return new Read(call, arguments, ToolResult.refusal(Code.INVALID_ARGUMENTS.name(),
							"message_id must be the label of an email that you got, such as S1"), null);
				}
				arguments = Map.of(AgentTools.MESSAGE_ID, id.get());
			}
			if (call.name().equals(ToolDefinitions.GMAIL_SEARCH) && !arguments.containsKey(AgentTools.FROM)) {
				// Models often leave it out, and the tool would then silently search only the last days
				arguments = new LinkedHashMap<>(arguments);
				arguments.put(AgentTools.FROM, budget.now(clock).atZone(clock.getZone()).truncatedTo(ChronoUnit.SECONDS).minusYears(1)
					.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
			}
			if (repeats.isRepetition(call.name(), arguments)) {
				return null;
			}
			return new Read(call, arguments, null, repeats.asked(call.name(), arguments));
		}

		private ToolResult result(Read read, int number) {
			if (read.refused() != null) {
				return tools.refuse(runId, read.call().name(), read.arguments(), number, read.refused());
			}
			return budget.inBranch(() -> budget.hasTimeFor(longestRead)
					? tools.call(runId, read.call().name(), read.arguments(), number)
					: tools.refuse(runId, read.call().name(), read.arguments(), number,
							ToolResult.refusal(Outcome.OUT_OF_TIME, "There is no time left for this read")));
		}

		/** The result as the model sees it. Only code says whether it is an error. */
		private String take(Read read, ToolResult result) {
			reads++;
			if (!result.error() && !history.fits(messages, result.content().toString())) {
				return leaveOut(read);
			}
			if (read.refused() == null) {
				ends.add(new ReadEnd(read.call().name(), !result.error(), result.content().path("records").size()));
			}
			ObjectNode answer = JsonMapper.shared().createObjectNode();
			answer.put("is_error", result.error());
			Optional<SourceType> source = definitions.find(read.call().name()).map(Definition::source);
			if (result.error()) {
				answer.put("code", result.errorCode());
				answer.put("message", result.content().path("message").asString());
				if (result.errorCode().equals(Code.NOT_FOUND.name())) {
					gone = true;
					source.ifPresent(readable::add);
				}
				else if (result.errorCode().equals(ToolExecutor.APPROVAL_REQUIRED)) {
					needsApproval = true;
				}
				else if (Set.of(Code.PERMISSION_DENIED.name(), Code.CONNECTOR_UNAVAILABLE.name()).contains(result.errorCode())) {
					source.ifPresent(type -> failures.put(type, result.content().path("message").asString()));
				}
				return answer.toString();
			}
			source.ifPresent(readable::add);
			Added added = items.add(result.content(), read.opensEmail());
			if (added.somethingNew()) {
				read.foundSomethingNew().run();
			}
			answer.set("items", added.items());
			if (!read.opensEmail()) {
				answer.set("more_available", result.content().path("more_available"));
			}
			return answer.toString();
		}

		/** The result counts as not read. The history is shortened before the next step, so the model can ask again. */
		private String leaveOut(Read read) {
			if (!cannotShorten) {
				noSpace = true;
				read.foundSomethingNew().run();
			}
			ObjectNode answer = JsonMapper.shared().createObjectNode();
			answer.put("is_error", true);
			answer.put("code", History.NO_SPACE);
			answer.put("message", cannotShorten ? "There is no space left for this result. Use what you have"
					: "There was no space for this result. Ask for it again if you still need it");
			return answer.toString();
		}

		/** Sources that failed and were never read. */
		private List<SourceType> missing() {
			return failures.keySet().stream().filter(source -> !readable.contains(source)).toList();
		}

		private Answer answer(String situation) {
			StringBuilder text = new StringBuilder(situation);
			missing().forEach(source -> text.append("\n- ").append(source.label()).append(" could not be read."));
			if (gone) {
				text.append("\n- An email that was to be opened does not exist any more.");
			}
			return finalAnswer.runAfter(messages, list, maxOutputTokens,
					Map.of("situation", text.toString().strip(), "request", request), this::check, listener, budget).value();
		}

		private List<String> check(Answer answer) {
			List<String> errors = new ArrayList<>();
			boolean asks = answer.status().equals("ask_user");
			if (answer.hasFindings()) {
				if (isNone(answer.answer())) {
					errors.add("answer must hold the answer when status is " + answer.status());
				}
				if (answer.answer().length() > MAX_ANSWER) {
					errors.add("answer is longer than " + MAX_ANSWER + " characters");
				}
				if (answer.sourceLabels().isEmpty()) {
					errors.add("source_labels is empty; name what the answer uses, or use not_found");
				}
				if (!items.labels().containsAll(answer.sourceLabels())) {
					errors.add("source_labels names a label that was not given");
				}
				answer.sourceLabels()
					.stream()
					.distinct()
					.filter(label -> items.isOpened(label) && passages(answer, label).isEmpty())
					.forEach(label -> errors.add("quotes has no words that occur in the text of " + label
							+ "; copy the words exactly, or leave this label out"));
			}
			else if (!isNone(answer.answer()) || !answer.sourceLabels().isEmpty()) {
				errors.add("status is " + answer.status() + ", so answer must be none and source_labels empty");
			}
			if (asks && (isNone(answer.question()) || answer.question().length() > MAX_QUESTION)) {
				errors.add("question must hold one question of at most " + MAX_QUESTION + " characters when status is ask_user");
			}
			if (!asks && !isNone(answer.question())) {
				errors.add("question must be none unless status is ask_user");
			}
			return errors;
		}

		/** Where the quotes of one source are, by their start. */
		private Map<Integer, Integer> passages(Answer answer, String label) {
			Map<Integer, Integer> found = new TreeMap<>();
			answer.quotes()
				.stream()
				.filter(quote -> quote.sourceLabel().equals(label))
				.flatMap(quote -> items.find(label, quote.quote()).stream())
				.forEach(passage -> found.merge(passage.start(), passage.length(), Math::max));
			return found;
		}

		private static boolean isNone(String text) {
			return text.isBlank() || text.strip().equalsIgnoreCase(NONE);
		}

		/** The model needs no more reads. Code decides what that is worth. */
		private Outcome finish() {
			if (reads > 0 && readable.isEmpty()) {
				return new Outcome(Status.FAILED, Outcome.RETRIEVAL_FAILED, (failures.isEmpty() ? "I could not read anything"
						: String.join(". ", failures.values())) + ". I did not guess an answer.");
			}
			Answer answer;
			try {
				answer = answer("");
			}
			catch (ModelException ex) {
				if (LIMITS.contains(ex.getReason())) {
					return listed(ex.getReason().name());
				}
				throw ex;
			}
			if (answer != null && answer.status().equals("ask_user")) {
				return new Outcome(Status.COMPLETED, Outcome.HANDED_OVER, answer.question().strip());
			}
			Verdict verdict = CompletionCheck.decide((answer == null) ? Claim.NONE : answer.claim(),
					new Found(reads, readable, Set.copyOf(missing()), (answer == null) ? 0 : proven(answer),
							items.anyTruncated()));
			if (verdict.status() == Status.FAILED) {
				return new Outcome(verdict.status(), verdict.stopReason(), verdict.stopReason().equals(Outcome.NO_DECISION)
						? "I could not decide how to look for this. Please say it in another way."
						: lookedAt() + ", but could not give an answer that I can prove from it.");
			}
			String notRead = missing().isEmpty() ? "" : "\n\nI could not read "
					+ missing().stream().map(SourceType::label).collect(Collectors.joining(" and ")) + ", so this may be incomplete.";
			if (answer.hasFindings()) {
				return found(verdict.status(), verdict.stopReason(), answer.answer().strip() + notRead, answer);
			}
			String nothing = lookedAt() + ", but did not find the answer."
					+ (gone ? " An email that I wanted to open is no longer in Gmail." : "");
			String cut = items.anyTruncated() ? " One of the emails is so long that I read only its beginning." : "";
			return new Outcome(verdict.status(), verdict.stopReason(), nothing + cut + notRead);
		}

		/** How many sources of the answer were really given to the model. */
		private int proven(Answer answer) {
			return (int) answer.sourceLabels().stream().filter(items.labels()::contains).count();
		}

		/** Where the app looked, for a reply without an answer. */
		private String lookedAt() {
			List<String> parts = new ArrayList<>();
			if (readable.contains(SourceType.GMAIL)) {
				int opened = items.openedEmails();
				parts.add(count(items.count(SourceType.GMAIL), "email") + " in Gmail" + ((opened > 0) ? ", " + opened + " of them in full" : ""));
			}
			if (readable.contains(SourceType.CALENDAR)) {
				parts.add(count(items.count(SourceType.CALENDAR), "event") + " in Google Calendar");
			}
			return parts.isEmpty() ? "I looked at what this conversation already knows"
					: "I looked at " + String.join(" and at ", parts);
		}

		private static String count(int number, String name) {
			return number + " " + name + ((number == 1) ? "" : "s");
		}

		/** Ends the run before the model was ready, with what was found so far. */
		private Outcome stop(String reason) {
			if (items.readLabels().isEmpty()) {
				return new Outcome(Status.LIMIT_REACHED, reason, why(reason) + " I had not found anything yet.");
			}
			Answer answer;
			try {
				answer = answer("- The program stopped the reading early, so there can be more than what was read.");
			}
			catch (ModelException ex) {
				// What was read is still worth showing, also when the model fails now.
				answer = null;
			}
			return (answer != null && answer.hasFindings())
					? found(Status.LIMIT_REACHED, reason, why(reason) + " This is what I found so far:\n\n" + answer.answer().strip(),
							answer)
					: listed(reason);
		}

		/** Without the model: names what was read. */
		private Outcome listed(String reason) {
			List<String> labels = items.readLabels();
			if (labels.isEmpty()) {
				return new Outcome(Status.LIMIT_REACHED, reason, why(reason) + " I had not found anything yet.");
			}
			List<String> shown = labels.subList(0, Math.min(labels.size(), MAX_LISTED));
			String more = (labels.size() > MAX_LISTED) ? " The first " + MAX_LISTED + " of " + labels.size() + " are:" : "";
			return new Outcome(Status.LIMIT_REACHED, reason,
					why(reason) + " I have no answer yet, but I read these emails and events." + more,
					items.evidence(runId, shown));
		}

		private static String why(String reason) {
			return switch (reason) {
				case Outcome.NO_PROGRESS -> "I stopped because I was repeating the same reads without finding anything new.";
				case "STEP_LIMIT" -> "I stopped because I used all the steps that one question may take.";
				case "TOKEN_LIMIT" -> "I stopped because I used all the text that one question may take.";
				case "COST_LIMIT" -> "I stopped because I used all the money that one question may cost.";
				default -> "I stopped because this took too long.";
			};
		}

		private Outcome found(Status status, String reason, String text, Answer answer) {
			List<String> labels = answer.sourceLabels().stream().distinct().toList();
			List<EvidencePassage> proven = new ArrayList<>();
			for (int i = 0; i < labels.size(); i++) {
				int position = i + 1;
				passages(answer, labels.get(i))
					.forEach((start, length) -> proven.add(new EvidencePassage(runId, position, start, length)));
			}
			return new Outcome(status, reason, text, items.evidence(runId, labels), proven);
		}

	}

}
