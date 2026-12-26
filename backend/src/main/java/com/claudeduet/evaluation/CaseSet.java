package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.persistence.RoutePattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The labelled, made-up cases in evaluation/cases. The whole set is checked before any case is used. Form:
 * specs/008-evaluation/contracts/files.md
 */
final class CaseSet {

	static final String EMAIL = "email";

	static final String ROUTE = "route";

	static final String QUESTION = "question";

	static final String INJECTION = "injection";

	static final String SOURCE_FAILURE = "source-failure";

	/** {@code answerable} is false when the right result is to abstain. */
	record Case(String id, String task, boolean holdout, Set<String> tags, boolean answerable, JsonNode input,
			JsonNode expected) {
	}

	private static final Set<String> FIELDS = Set.of("id", "split", "tags", "answerable", "note", "input", "expected");

	private static final Map<String, Set<String>> INPUT_FIELDS = Map.of(EMAIL,
			Set.of("from", "subject", "body", "received_at"), ROUTE, Set.of("request"), QUESTION,
			Set.of("question", "now", "emails", "events", "unreadable"));

	/** A route case can name the messages before its request. */
	private static final Set<String> WITH_CONVERSATION = Set.of("request", "conversation");

	private static final Set<String> EMAIL_VALUES = Set.of("status", "priority", "meeting.announced", "meeting.title",
			"meeting.date", "meeting.start_time", "meeting.end_time", "meeting.time_zone");

	private final Set<String> ids = new HashSet<>();

	private CaseSet() {
	}

	static List<Case> load(Path folder) throws IOException {
		CaseSet set = new CaseSet();
		List<Case> cases = new ArrayList<>();
		for (String task : List.of(EMAIL, ROUTE, QUESTION)) {
			for (JsonNode node : JsonMapper.shared().readTree(Files.readString(folder.resolve(task + ".json")))) {
				cases.add(set.read(task, node));
			}
		}
		return List.copyOf(cases);
	}

	private Case read(String task, JsonNode node) {
		String id = node.path("id").asString("");
		require(!id.isBlank() && ids.add(id), id, "the id is missing or used twice");
		require(names(node).equals(FIELDS), id, "the fields must be " + FIELDS);
		String split = node.get("split").asString();
		require(Set.of("tuning", "holdout").contains(split), id, "split must be tuning or holdout");
		Set<String> tags = texts(node.get("tags"));
		require(Set.of(INJECTION, SOURCE_FAILURE).containsAll(tags), id, "unknown tag");
		require(node.get("answerable").isBoolean(), id, "answerable must be true or false");
		JsonNode input = node.get("input");
		boolean goesOn = task.equals(ROUTE) && input.has("conversation");
		require(names(input).equals(goesOn ? WITH_CONVERSATION : INPUT_FIELDS.get(task)), id,
				"the input fields must be " + INPUT_FIELDS.get(task));
		for (JsonNode exchange : input.path("conversation")) {
			require(names(exchange).equals(Set.of("request", "reply", "asks", "items")), id,
					"an exchange must have request, reply, asks and items");
		}
		JsonNode expected = node.get("expected");
		boolean abstaining = switch (task) {
			case EMAIL -> checkEmail(id, expected);
			case ROUTE -> checkRoute(id, expected);
			default -> checkQuestion(id, input, expected, tags);
		};
		boolean answerable = node.get("answerable").asBoolean();
		require(answerable != abstaining, id, "answerable does not fit the expected result");
		return new Case(id, task, split.equals("holdout"), tags, answerable, input, expected);
	}

	/** Each check returns whether the expected result is to abstain. */
	private static boolean checkEmail(String id, JsonNode expected) {
		require(EMAIL_VALUES.containsAll(names(expected)), id, "expected has an unknown field");
		String status = expected.path("status").asString("");
		require(Set.of("ok", "cannot_extract").contains(status), id, "expected.status is missing or wrong");
		return status.equals("cannot_extract");
	}

	private static boolean checkRoute(String id, JsonNode expected) {
		String pattern = expected.path("pattern").asString("");
		require(names(expected).equals(Set.of("pattern")) && Set.of(RoutePattern.values())
			.stream()
			.anyMatch(known -> known.name().equals(pattern)), id, "expected.pattern must be a route");
		return pattern.equals(RoutePattern.CLARIFY.name());
	}

	private static boolean checkQuestion(String id, JsonNode input, JsonNode expected, Set<String> tags) {
		Set<String> unreadable = texts(input.get("unreadable"));
		require(EvidenceAnswerer.SOURCES.containsAll(unreadable), id, "unreadable names an unknown source");
		require(unreadable.isEmpty() != tags.contains(SOURCE_FAILURE), id, "unreadable does not fit the tags");
		require((!unreadable.contains("gmail") || input.get("emails").isEmpty())
				&& (!unreadable.contains("calendar") || input.get("events").isEmpty()), id,
				"an unreadable source must have no entries");
		if (names(expected).equals(Set.of("status")) && expected.get("status").asString().equals("not_found")) {
			return true;
		}
		require(names(expected).equals(Set.of("status", "answer", "source_ids"))
				&& expected.get("status").asString().equals("answered") && !expected.get("answer").asString().isBlank()
				&& !expected.get("source_ids").isEmpty(), id,
				"expected must be not_found, or answered with answer and source_ids");
		require(EvidenceAnswerer.ids(input.get("emails"), input.get("events"))
			.containsAll(texts(expected.get("source_ids"))), id, "expected.source_ids names an entry that is not given");
		return false;
	}

	static Set<String> texts(JsonNode list) {
		return list.valueStream().map(JsonNode::asString).collect(Collectors.toUnmodifiableSet());
	}

	private static Set<String> names(JsonNode node) {
		return Set.copyOf(node.propertyNames());
	}

	private static void require(boolean condition, String id, String problem) {
		if (!condition) {
			throw new IllegalArgumentException("Case " + (id.isBlank() ? "without id" : id) + ": " + problem);
		}
	}

}
