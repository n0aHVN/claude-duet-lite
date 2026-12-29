package com.claudeduet.orchestrator;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Lets the model say which finding about emails and which about the calendar speak about the same meeting, and whether they
 * agree. It returns labels and fixed words only, so it cannot write anything into the report. Code drops a pair whose email
 * names neither the event nor its day.
 */
@Component
class FindingPairs {

	private static final int MAX_PAIRS = 10;

	private static final Pattern NO_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");

	/** Words of a title that many meetings share. */
	private static final Set<String> COMMON = Set.of("meeting", "meet", "call", "sync", "review", "demo", "session", "event",
			"weekly", "daily", "monthly", "team", "with", "the", "and", "for", "about", "họp", "cuộc", "buổi", "lịch", "gặp", "với",
			"về", "và", "của", "tuần", "tháng", "ngày", "hàng", "nhóm");

	enum Relation {

		AGREE, DISAGREE

	}

	enum About {

		TIME, PLACE, STATE

	}

	/** {@code email} and {@code event} are labels of findings, such as E1 and C1. */
	record Pair(String email, String event, About about, Relation relation) {
	}

	record Answer(List<Pair> pairs) {
	}

	private final CheckedCall<Answer> call;

	FindingPairs(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("review-pairs", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Answer.class));
	}

	/**
	 * Empty when the findings could not be compared: the model failed, gave two invalid answers, or a limit was reached. The
	 * findings are still worth showing then.
	 */
	Optional<List<Pair>> compare(WorkerResult emails, WorkerResult events, ModelCallListener listener, RunBudget budget) {
		Map<String, String> values = Map.of("emails", forModel(emails), "events", forModel(events));
		try {
			return Optional.ofNullable(call.run(values, answer -> errors(answer, labels(emails), labels(events)), listener, budget)
				.value())
				.map(answer -> answer.pairs().stream().filter(pair -> sameMeeting(pair, emails, events)).toList());
		}
		catch (ModelException ex) {
			return Optional.empty();
		}
	}

	private static List<String> errors(Answer answer, Set<String> emails, Set<String> events) {
		List<String> errors = new ArrayList<>();
		if (answer.pairs().size() > MAX_PAIRS) {
			errors.add("pairs must have at most " + MAX_PAIRS + " entries");
		}
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < answer.pairs().size(); i++) {
			Pair pair = answer.pairs().get(i);
			String place = "pairs[" + i + "]";
			if (!emails.contains(pair.email())) {
				errors.add(place + ".email must be a label of the email findings");
			}
			if (!events.contains(pair.event())) {
				errors.add(place + ".event must be a label of the calendar findings");
			}
			if (!seen.add(pair.email() + " " + pair.event() + " " + pair.about())) {
				errors.add(place + " repeats an entry with the same labels and the same about");
			}
		}
		return errors;
	}

	private static boolean sameMeeting(Pair pair, WorkerResult emails, WorkerResult events) {
		return sameMeeting(finding(emails, pair.email()).finding().statement() + " " + details(emails, pair.email(), "subject"),
				details(events, pair.event(), "title"), details(events, pair.event(), "start"));
	}

	/** The model sometimes pairs two meetings that only start at the same hour, so the email has to name the event or its day. */
	static boolean sameMeeting(String email, String title, String start) {
		String text = email.toLowerCase(Locale.ROOT);
		return namesTitle(text, title.toLowerCase(Locale.ROOT)) || namesDay(text, start);
	}

	private static boolean namesTitle(String email, String title) {
		Set<String> words = NO_WORD.splitAsStream(title)
			.filter(word -> word.length() > 1 && !COMMON.contains(word) && !word.chars().allMatch(Character::isDigit))
			.collect(Collectors.toSet());
		// Such as "Weekly review": then only the whole title says which meeting it is
		return words.isEmpty() ? !title.isBlank() && email.contains(title.strip())
				: NO_WORD.splitAsStream(email).anyMatch(words::contains);
	}

	/** {@code start} begins with the day, such as 2027-01-11. */
	private static boolean namesDay(String email, String start) {
		if (start.length() < "yyyy-MM-dd".length()) {
			return false;
		}
		LocalDate date = LocalDate.parse(start.substring(0, "yyyy-MM-dd".length()));
		String day = "0?" + date.getDayOfMonth();
		String month = "0?" + date.getMonthValue();
		String name = "(" + name(date.getMonth(), TextStyle.FULL) + "|" + name(date.getMonth(), TextStyle.SHORT) + ")";
		return Stream
			.of(date.toString(), day + "/" + month, day + "(st|nd|rd|th)? (of )?" + name, name + "\\.? " + day + "(st|nd|rd|th)?",
					day + " tháng " + month)
			.anyMatch(form -> Pattern.compile("(?<![\\p{L}\\p{N}/])" + form + "(?![\\p{L}\\p{N}])").matcher(email).find());
	}

	private static String name(Month month, TextStyle style) {
		return month.getDisplayName(style, Locale.ENGLISH).toLowerCase(Locale.ROOT);
	}

	private static Checked finding(WorkerResult result, String label) {
		return result.findings().stream().filter(finding -> finding.label().equals(label)).findFirst().orElseThrow();
	}

	/** One detail of every source of a finding. */
	private static String details(WorkerResult result, String label, String name) {
		return finding(result, label).finding().sources().stream().distinct()
			.flatMap(source -> result.items().detail(source, name).stream()).collect(Collectors.joining(" "));
	}

	private static Set<String> labels(WorkerResult result) {
		return result.findings().stream().map(Checked::label).collect(Collectors.toSet());
	}

	/** JSON, so that text of an email cannot look like another finding. */
	private static String forModel(WorkerResult result) {
		ArrayNode all = JsonMapper.shared().createArrayNode();
		for (Checked finding : result.findings()) {
			ObjectNode one = all.addObject();
			one.put("label", finding.label());
			one.put("statement", finding.finding().statement());
			one.put("uncertain", finding.finding().uncertain());
			ArrayNode sources = one.putArray("sources");
			finding.finding().sources().stream().distinct().map(result.items()::details).forEach(sources::add);
		}
		return all.toPrettyString();
	}

}
