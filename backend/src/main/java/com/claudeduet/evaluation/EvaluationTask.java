package com.claudeduet.evaluation;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.claudeduet.evaluation.EvidenceAnswerer.Answer;
import com.claudeduet.evaluation.EvidenceAnswerer.Question;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.ConversationContext.LastReply;
import com.claudeduet.conversation.ConversationContext.Past;
import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.Email;
import com.claudeduet.llm.EmailAnalysis;
import com.claudeduet.llm.EmailAnalyzer;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator.Result;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.routing.Capability;
import com.claudeduet.routing.PolicyEngine;
import com.claudeduet.routing.PolicyEngine.Resources;
import com.claudeduet.routing.RequestAnalysis;
import com.claudeduet.routing.RequestAnalyzer;
import com.claudeduet.routing.WorkflowRegistry;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** One kind of case: how the app handles its input, and how fixed rules grade the answers. No model grades. */
interface EvaluationTask {

	/**
	 * {@code firstRight} means that the first answer was already right, before any check or correction.
	 * {@code result} says in short what came, for the list of wrong cases.
	 */
	record Grade(boolean right, boolean abstained, boolean firstValid, boolean firstRight, String result) {
	}

	/** Runs the same code and checks as the app. Never gets the expected result. */
	Outcome<?> run(JsonNode input);

	/** {@code answers} holds the raw answers of one case: the first one and perhaps its correction. */
	Grade grade(JsonNode input, JsonNode expected, List<String> answers);

	PromptTemplate prompt();

	static Map<String, EvaluationTask> all(ModelClient model) {
		return Map.of(CaseSet.EMAIL, new EmailTask(new EmailAnalyzer(model)), CaseSet.ROUTE,
				new RouteTask(new RequestAnalyzer(model, new WorkflowRegistry())), CaseSet.QUESTION,
				new QuestionTask(new EvidenceAnswerer(model)));
	}

	record EmailTask(EmailAnalyzer analyzer) implements EvaluationTask {

		@Override
		public Outcome<EmailAnalysis> run(JsonNode input) {
			return analyzer.analyze(email(input), ModelCallListener.NONE);
		}

		@Override
		public Grade grade(JsonNode input, JsonNode expected, List<String> answers) {
			Result<EmailAnalysis> first = analyzer.check(answers.getFirst(), email(input));
			Result<EmailAnalysis> last = analyzer.check(answers.getLast(), email(input));
			List<String> wrong = last.valid() ? differences(expected, answers.getLast()) : last.errors();
			return new Grade(wrong.isEmpty(), last.valid() && last.value().status().equals("cannot_extract"),
					first.valid(), first.valid() && differences(expected, answers.getFirst()).isEmpty(),
					wrong.isEmpty() ? "as expected" : String.join("; ", wrong));
		}

		private static List<String> differences(JsonNode expected, String answer) {
			JsonNode actual = JsonMapper.shared().readTree(answer);
			return expected.properties()
				.stream()
				.filter(entry -> !value(actual, entry.getKey()).equals(entry.getValue().asString()))
				.map(entry -> entry.getKey() + " is " + value(actual, entry.getKey()))
				.toList();
		}

		private static String value(JsonNode answer, String path) {
			return answer.at("/" + path.replace('.', '/')).asString();
		}

		private static Email email(JsonNode input) {
			return new Email(input.get("from").asString(), input.get("subject").asString(), input.get("body").asString(),
					ZonedDateTime.parse(input.get("received_at").asString()));
		}

		@Override
		public PromptTemplate prompt() {
			return analyzer.template();
		}

	}

	/** Grades the route after the policy engine, as if both workers and enough budget were available. */
	record RouteTask(RequestAnalyzer analyzer) implements EvaluationTask {

		private static final Resources RESOURCES = new Resources(Set.of(Capability.GMAIL, Capability.CALENDAR), true);

		@Override
		public Outcome<RequestAnalysis> run(JsonNode input) {
			return analyzer.analyze(input.get("request").asString(), conversation(input), ModelCallListener.NONE);
		}

		@Override
		public Grade grade(JsonNode input, JsonNode expected, List<String> answers) {
			RoutePattern wanted = RoutePattern.valueOf(expected.get("pattern").asString());
			ConversationContext conversation = conversation(input);
			Result<RequestAnalysis> first = analyzer.check(answers.getFirst(), conversation);
			RequestAnalysis last = analyzer.check(answers.getLast(), conversation).value();
			RoutePattern selected = new PolicyEngine(new WorkflowRegistry())
				.select(last, (last != null) ? last.named(conversation) : List.of(), RESOURCES)
				.selected();
			// The first answer counts as right only if the model itself recommended the route.
			return new Grade(selected == wanted, selected == RoutePattern.CLARIFY, first.valid(),
					first.valid() && first.value().recommendedPattern() == wanted, "selected " + selected);
		}

		@Override
		public PromptTemplate prompt() {
			return analyzer.template();
		}

		/** The messages before the request, oldest first. {@code asks} marks a reply that is a question. */
		private static ConversationContext conversation(JsonNode input) {
			List<Past> past = new ArrayList<>();
			LastReply last = LastReply.NONE;
			for (JsonNode exchange : input.path("conversation")) {
				List<Evidence> items = new ArrayList<>();
				for (JsonNode item : exchange.path("items")) {
					int position = items.size() + 1;
					Instant read = Instant.parse(item.get("read_at").asString());
					items.add(item.has("title")
							? Evidence.event(null, position, item.get("id").asString(), read, item.get("title").asString(),
									Instant.parse(item.get("starts_at").asString()),
									Instant.parse(item.get("ends_at").asString()), false)
							: Evidence.email(null, position, item.get("id").asString(), read, item.get("sender").asString(),
									item.get("subject").asString(), Instant.parse(item.get("sent_at").asString())));
				}
				past.add(new Past(exchange.get("request").asString(), exchange.get("reply").asString(), items));
				last = exchange.path("asks").asBoolean() ? LastReply.QUESTION : LastReply.ANSWER;
			}
			return ConversationContext.of(past, last, ZoneId.of("Asia/Ho_Chi_Minh"));
		}

	}

	record QuestionTask(EvidenceAnswerer answerer) implements EvaluationTask {

		@Override
		public Outcome<Answer> run(JsonNode input) {
			return answerer.answer(question(input));
		}

		@Override
		public Grade grade(JsonNode input, JsonNode expected, List<String> answers) {
			Result<Answer> first = answerer.check(answers.getFirst(), question(input));
			Result<Answer> last = answerer.check(answers.getLast(), question(input));
			return new Grade(right(expected, last), last.valid() && !last.value().found(), first.valid(),
					right(expected, first), !last.valid() ? String.join("; ", last.errors()) : last.value().found()
							? "answered " + last.value().answer() + " from " + last.value().sourceIds() : "not found");
		}

		private static boolean right(JsonNode expected, Result<Answer> result) {
			if (!result.valid() || !result.value().status().equals(expected.get("status").asString())) {
				return false;
			}
			return !result.value().found()
					|| (plain(result.value().answer()).equals(plain(expected.get("answer").asString()))
							&& result.value().sourceIds().containsAll(CaseSet.texts(expected.get("source_ids"))));
		}

		private static String plain(String value) {
			return value.strip().replaceAll("\\s+", " ").toLowerCase();
		}

		private static Question question(JsonNode input) {
			return new Question(input.get("question").asString(), input.get("now").asString(), input.get("emails"),
					input.get("events"), CaseSet.texts(input.get("unreadable")));
		}

		@Override
		public PromptTemplate prompt() {
			return answerer.template();
		}

	}

}
