package com.claudeduet.workflows;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.BriefFacts.Meeting;
import org.springframework.stereotype.Component;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Lets the model write the sentences of the brief. Times, titles, order and sources are written by {@link BriefText}. */
@Component
class BriefWriter {

	static final String NONE = "none";

	private static final int MAX_ACTIONS = 5;

	/** The model is asked for 200, because it counts badly. */
	private static final int MAX_LINE = 300;

	/** Labels that the model wrote into a sentence, such as " [E1][M2]". The user does not know them. */
	private static final String LABELS = "\\s*\\[[EM]\\d+(,\\s*[EM]\\d+)*\\]";

	record Line(String label, String line) {
	}

	record Note(String meeting, String email, String note) {
	}

	record Action(String action, List<String> labels) {
	}

	/** The answer of the model. */
	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Written(String language, String today, List<Line> emails, List<Note> meetingNotes, List<Action> nextActions) {

		String line(String label) {
			return emails.stream().filter(line -> line.label().equals(label)).findFirst().orElseThrow().line();
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Written[" + language + "]";
		}

	}

	private final CheckedCall<Written> call;

	BriefWriter(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("brief-writing", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Written.class));
	}

	/**
	 * {@code values} are those of the prompt; {@code wholeBrief} is false when only emails are shown. Empty when the model
	 * twice gave nothing that passes the checks.
	 */
	Optional<Written> write(Map<String, String> values, List<Meeting> meetings, List<Mail> emails, boolean wholeBrief,
			ModelCallListener listener, RunBudget budget) {
		return Optional.ofNullable(
				call.run(values, written -> check(written, meetings, emails, wholeBrief), listener, budget).value())
			.map(written -> cleaned(written, meetings, emails));
	}

	private static String clean(String text) {
		return text.replaceAll(LABELS, "").strip();
	}

	/**
	 * Without labels in the sentences and without notes that connect nothing. Notes are an extra, so a wrong one is no
	 * reason to lose the whole brief.
	 */
	private static Written cleaned(Written written, List<Meeting> meetings, List<Mail> emails) {
		return new Written(written.language(), clean(written.today()),
				written.emails().stream().map(line -> new Line(line.label(), clean(line.line()))).toList(),
				written.meetingNotes()
					.stream()
					.filter(note -> meetings.stream().anyMatch(meeting -> meeting.label().equals(note.meeting()))
							&& emails.stream().anyMatch(mail -> mail.label().equals(note.email())))
					.map(note -> new Note(note.meeting(), note.email(), clean(note.note())))
					.toList(),
				written.nextActions().stream().map(action -> new Action(clean(action.action()), action.labels())).toList());
	}

	private static List<String> check(Written written, List<Meeting> meetings, List<Mail> emails, boolean wholeBrief) {
		List<String> errors = new ArrayList<>();
		Set<String> mails = emails.stream().map(Mail::label).collect(Collectors.toSet());
		Set<String> events = meetings.stream().map(Meeting::label).collect(Collectors.toSet());
		Set<String> over = meetings.stream().filter(Meeting::over).map(Meeting::label).collect(Collectors.toSet());

		List<String> lines = written.emails().stream().map(Line::label).toList();
		if (lines.size() != mails.size() || !Set.copyOf(lines).equals(mails)) {
			errors.add("emails must hold each given email label exactly once and no other");
		}
		if (!wholeBrief) {
			if (!isNone(written.today()) || !written.meetingNotes().isEmpty() || !written.nextActions().isEmpty()) {
				errors.add("parts is emails only, so today must be none and meeting_notes and next_actions empty");
			}
		}
		else if (isNone(written.today())) {
			errors.add("today must hold one sentence");
		}
		if (written.nextActions().size() > MAX_ACTIONS) {
			errors.add("next_actions has more than " + MAX_ACTIONS + " entries");
		}
		Set<String> known = new HashSet<>(mails);
		known.addAll(events);
		for (Action action : written.nextActions()) {
			if (action.labels().isEmpty() || !known.containsAll(action.labels())) {
				errors.add("each next action must name at least one given label and no other");
			}
			if (action.labels().stream().anyMatch(over::contains)) {
				errors.add("a next action names a meeting that is over");
			}
		}
		List<String> texts = new ArrayList<>(List.of(written.today()));
		written.emails().forEach(line -> texts.add(line.line()));
		written.meetingNotes().forEach(note -> texts.add(note.note()));
		written.nextActions().forEach(action -> texts.add(action.action()));
		if (texts.stream().anyMatch(text -> text.isBlank() || text.length() > MAX_LINE)) {
			errors.add("every text must have 1 to 200 characters");
		}
		return errors.stream().distinct().toList();
	}

	private static boolean isNone(String text) {
		return text.isBlank() || text.strip().equalsIgnoreCase(NONE);
	}

}
