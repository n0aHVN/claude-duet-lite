package com.claudeduet.harness;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Supplier;

import com.claudeduet.llm.CannotContinueException;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelClient.ToolCall;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.SavedCalls;
import com.claudeduet.mcp.ToolResult;
import com.claudeduet.persistence.RunStep;
import com.claudeduet.persistence.RunStep.Kind;
import com.claudeduet.persistence.RunStep.Status;
import com.claudeduet.persistence.RunStepRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The finished steps of one run. A run that continues is executed again from the top: the model's saved answers come from
 * here, reads are done again. When a read finds something else than before, the later answers no longer fit and are
 * dropped, and the model is asked again from there. The content of a read is never saved. Workers that run at the same
 * time each have a scope, so that they cannot take or drop each other's steps.
 */
public class StepLog implements SavedCalls {

	private static final String RECORDS = "records";

	private static final String SOURCE_ID = "source_id";

	/** Ends the scope in the key of a step. Keys without it belong to the run itself. */
	private static final String END = ":";

	private final UUID runId;

	private final RunStepRepository steps;

	/** Saved steps that this execution has not reached yet, by key. */
	private final Map<String, RunStep> waiting = new HashMap<>();

	/** How many steps with the same name were reached. */
	private final Map<String, Integer> reached = new HashMap<>();

	/** By scope. */
	private final Map<String, List<Reply>> discarded = new HashMap<>();

	private final Set<String> closed = new HashSet<>();

	StepLog(UUID runId, RunStepRepository steps) {
		this.runId = runId;
		this.steps = steps;
		steps.findByKeyRunId(runId)
			.stream()
			.filter(step -> step.getKind() != Kind.CHANGE)
			.forEach(step -> waiting.put(step.getKey().stepKey(), step));
	}

	/** Steps of an earlier execution that can still be used. */
	public synchronized int size() {
		return waiting.size();
	}

	@Override
	public Optional<Reply> next(PromptTemplate prompt) {
		return next("", prompt);
	}

	@Override
	public void save(PromptTemplate prompt, Reply reply) {
		save("", prompt, reply);
	}

	@Override
	public List<Reply> takeDiscarded() {
		return takeDiscarded("");
	}

	@Override
	public SavedCalls scope(String name) {
		return new SavedCalls() {

			@Override
			public Optional<Reply> next(PromptTemplate prompt) {
				return StepLog.this.next(name, prompt);
			}

			@Override
			public void save(PromptTemplate prompt, Reply reply) {
				StepLog.this.save(name, prompt, reply);
			}

			@Override
			public List<Reply> takeDiscarded() {
				return StepLog.this.takeDiscarded(name);
			}

			@Override
			public void close() {
				synchronized (StepLog.this) {
					closed.add(name);
				}
			}

		};
	}

	private static String key(String scope, String name) {
		return scope.isEmpty() ? name : scope + END + name;
	}

	private static String scopeOf(String key) {
		return key.contains(END) ? key.substring(0, key.indexOf(END)) : "";
	}

	private synchronized Optional<Reply> next(String scope, PromptTemplate prompt) {
		String name = key(scope, prompt.name());
		String key = name + "-" + (reached.getOrDefault(name, 0) + 1);
		RunStep step = waiting.remove(key);
		if (step == null) {
			return Optional.empty();
		}
		if (!prompt.sha256().equals(step.getPromptHash())) {
			throw new CannotContinueException("The prompt " + prompt.name() + " was changed");
		}
		reached.merge(name, 1, Integer::sum);
		return Optional.of(JsonMapper.shared().convertValue(step.getResult(), Reply.class));
	}

	private void save(String scope, PromptTemplate prompt, Reply reply) {
		String name = key(scope, prompt.name());
		int number;
		synchronized (this) {
			if (closed.contains(scope)) {
				return;
			}
			number = reached.merge(name, 1, Integer::sum);
		}
		steps.save(RunStep.model(runId, name + "-" + number, prompt.sha256(), toMap(storable(reply))));
	}

	private synchronized List<Reply> takeDiscarded(String scope) {
		List<Reply> taken = discarded.remove(scope);
		return (taken != null) ? taken : List.of();
	}

	/** Does the read and gives only what it found the first time, in the same order. */
	ToolResult read(String scope, String tool, Map<String, Object> arguments, Supplier<ToolResult> read) {
		RunStep before;
		String key;
		synchronized (this) {
			// The key shows that the values are the same without holding them
			String name = key(scope, "read-" + PromptTemplate.sha256(tool + JsonMapper.shared().writeValueAsString(new TreeMap<>(arguments))).substring(0, 16));
			key = name + "-" + reached.merge(name, 1, Integer::sum);
			before = waiting.remove(key);
		}
		ToolResult now = read.get();
		if (before != null) {
			Optional<ToolResult> same = asBefore(before.getResult(), now);
			if (same.isPresent()) {
				return same.get();
			}
		}
		synchronized (this) {
			if (closed.contains(scope)) {
				return now;
			}
		}
		discardTheRest(scope);
		steps.save(RunStep.read(runId, key, found(now)));
		return now;
	}

	private static Map<String, Object> found(ToolResult result) {
		return result.error() ? Map.of("error", result.errorCode()) : Map.of("ids", ids(result));
	}

	private static List<String> ids(ToolResult result) {
		return result.content().path(RECORDS).valueStream().map(record -> record.path(SOURCE_ID).asString()).toList();
	}

	/** Empty when something that was found is not there any more, or when only one of both was an error. */
	private static Optional<ToolResult> asBefore(Map<String, Object> before, ToolResult now) {
		if (now.error() || before.containsKey("error")) {
			return found(now).equals(before) ? Optional.of(now) : Optional.empty();
		}
		Map<String, JsonNode> records = new HashMap<>();
		now.content().path(RECORDS).forEach(record -> records.put(record.path(SOURCE_ID).asString(), record));
		List<?> ids = (List<?>) before.get("ids");
		if (!records.keySet().containsAll(ids)) {
			return Optional.empty();
		}
		ObjectNode content = ((ObjectNode) now.content()).deepCopy();
		ArrayNode kept = content.putArray(RECORDS);
		ids.forEach(id -> kept.add(records.get(id)));
		return Optional.of(new ToolResult(false, content));
	}

	/** The later steps of this scope, and those of the run itself: they come after its workers. */
	private void discardTheRest(String scope) {
		Set<String> keys = new HashSet<>();
		synchronized (this) {
			waiting.keySet()
				.stream()
				.filter(key -> scope.isEmpty() || scopeOf(key).isEmpty() || scopeOf(key).equals(scope))
				.forEach(keys::add);
			for (String key : keys) {
				RunStep step = waiting.remove(key);
				if (step.getKind() == Kind.MODEL) {
					discarded.computeIfAbsent(scopeOf(key), any -> new ArrayList<>())
						.add(JsonMapper.shared().convertValue(step.getResult(), Reply.class));
				}
			}
		}
		if (keys.isEmpty()) {
			return;
		}
		steps.deleteSteps(runId, keys);
	}

	/**
	 * Makes a change once. Its key is saved before, so after an interruption the app looks whether the change happened.
	 * @param find the ID of what was made, or empty when it does not exist
	 * @param make makes it and returns its ID
	 */
	public String change(String key, Supplier<Optional<String>> find, Supplier<String> make) {
		Optional<RunStep> before = steps.findById(new RunStep.Key(runId, key));
		if (before.isPresent() && before.get().getStatus() == Status.DONE) {
			return String.valueOf(before.get().getResult().get("id"));
		}
		if (before.isEmpty()) {
			steps.save(RunStep.change(runId, key, null));
		}
		String id = before.flatMap(step -> find.get()).orElseGet(make);
		steps.save(RunStep.change(runId, key, Map.of("id", id)));
		return id;
	}

	/** PostgreSQL cannot store the character NUL. */
	private static Reply storable(Reply reply) {
		return new Reply(clean(reply.content()), reply.modelId(), reply.inputTokens(), reply.outputTokens(), reply.costUsd(),
				reply.stopReason(), reply.toolCalls()
					.stream()
					.map(call -> new ToolCall(clean(call.id()), clean(call.name()), clean(call.arguments())))
					.toList());
	}

	private static String clean(String text) {
		return (text == null) ? null : text.replace("\0", "");
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object> toMap(Reply reply) {
		return JsonMapper.shared().convertValue(reply, LinkedHashMap.class);
	}

}
