package com.claudeduet.workflows;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

import com.claudeduet.connectors.gmail.OutgoingMessage;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.routing.RunService;
import org.springframework.stereotype.Component;

/**
 * Selects the recipient of a new email from what the user typed in this conversation. An address in an email, an event, an
 * answer of the app or the output of a model never counts. See specs/005-approval-send-reply/research.md, R12.
 */
@Component
public class TypedAddresses {

	/** Shorter names are too easily a part of another one, such as "An" in "lan". */
	private static final int SHORT_NAME = 3;

	/** {@code address} is null when the user has to type it. {@code several} means that more than one could be meant. */
	record Selection(String address, boolean several) {

		private static final Selection NONE = new Selection(null, false);

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Selection[" + (address != null) + ", " + several + "]";
		}

	}

	private final RunRepository runs;

	TypedAddresses(RunRepository runs) {
		this.runs = runs;
	}

	/**
	 * {@code messages} are those of the user for this email, newest first. {@code person} is the name from the model, or
	 * null; it counts only when the user wrote it. {@code waiting} is the address of the card that the user changes, or null.
	 */
	Selection select(Run run, List<String> messages, String person, String waiting) {
		for (String message : messages) {
			List<String> typed = candidates(message);
			if (typed.size() > 1) {
				return new Selection(null, true);
			}
			if (typed.size() == 1) {
				return OutgoingMessage.isAddress(typed.getFirst()) ? new Selection(typed.getFirst(), false) : Selection.NONE;
			}
		}
		String name = (person == null || person.contains("@")) ? "" : words(person);
		if (name.isEmpty() || messages.stream().noneMatch(message -> names(message, name))) {
			return (waiting != null) ? new Selection(waiting, false) : Selection.NONE;
		}
		List<String> fitting = fitting(history(run), name);
		return (fitting.size() == 1) ? new Selection(fitting.getFirst(), false) : new Selection(null, fitting.size() > 1);
	}

	/** Whether this address stands in a message that the user typed in the conversation of this run. */
	public boolean isTyped(UUID runId, String address) {
		return runs.findById(runId)
			.stream()
			.flatMap(run -> history(run).stream())
			.flatMap(run -> candidates(run.getRequest()).stream())
			.anyMatch(typed -> OutgoingMessage.isAddress(typed) && typed.equalsIgnoreCase(address));
	}

	/** Whether the app answered this message with a question. */
	static boolean isQuestion(Run run) {
		return run.getStopReason() != null && RunService.QUESTIONS.contains(run.getStopReason());
	}

	/** Newest first, with this run. */
	private List<Run> history(Run run) {
		return (run.getConversationId() == null) ? List.of(run)
				: runs.findTop50ByConversationIdAndRequestIsNotNullOrderByStartedAtDesc(run.getConversationId());
	}

	/** The typed addresses that belong to this name: by their first part, or because the message with them names the person. */
	private static List<String> fitting(List<Run> history, String name) {
		List<String> fitting = new ArrayList<>();
		for (int i = 0; i < history.size(); i++) {
			String message = history.get(i).getRequest();
			// "lan@example.com" after "Which address does Lan have?" belongs to the message before the question
			boolean answers = i + 1 < history.size() && isQuestion(history.get(i + 1));
			boolean named = names(message, name) || (answers && names(history.get(i + 1).getRequest(), name));
			for (String typed : candidates(message)) {
				if (OutgoingMessage.isAddress(typed) && (named || holds(typed, name))
						&& fitting.stream().noneMatch(typed::equalsIgnoreCase)) {
					fitting.add(typed);
				}
			}
		}
		return fitting;
	}

	/** Everything that looks like an address, also when it is incomplete or has letters that we do not write to. */
	private static List<String> candidates(String message) {
		List<String> found = new ArrayList<>();
		for (String part : message.split("[\\s<>()\\[\\],;:\"“”„«»]+")) {
			String word = part.replaceAll("^['‘’.]+|['‘’.!?…]+$", "");
			if (word.indexOf('@') > 0 && found.stream().noneMatch(word::equalsIgnoreCase)) {
				found.add(word);
			}
		}
		return found;
	}

	private static boolean names(String message, String name) {
		String text = Arrays.stream(message.split("\\s+")).filter(word -> !word.contains("@")).collect(Collectors.joining(" "));
		return (" " + words(text) + " ").contains(" " + name + " ");
	}

	private static boolean holds(String address, String name) {
		String first = words(address.substring(0, address.indexOf('@')));
		String joined = name.replace(" ", "");
		return (joined.length() < SHORT_NAME) ? (" " + first + " ").contains(" " + joined + " ")
				: first.replace(" ", "").contains(joined);
	}

	/** Lower case words without accents. */
	private static String words(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFD)
			.replaceAll("\\p{M}+", "")
			.replace('đ', 'd')
			.replace('Đ', 'd')
			.toLowerCase(Locale.ROOT)
			.replaceAll("[^\\p{L}\\p{N}]+", " ")
			.strip();
	}

}
