package com.claudeduet.conversation;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.claudeduet.grounding.FoundEntries;
import com.claudeduet.persistence.Evidence;

/**
 * What a message may refer to: the exchanges before it, oldest first, and the emails and events that their replies named.
 * The texts come from the user, the model and other people's emails, so they are data.
 */
public record ConversationContext(List<Exchange> exchanges, List<KnownItem> items, LastReply lastReply) {

	/** For a message that needs nothing from before. */
	public static final ConversationContext NEW = new ConversationContext(List.of(), List.of(), LastReply.NONE);

	private static final int MAX_ITEMS = 30;

	private static final String NONE = "none";

	public enum LastReply {

		NONE, QUESTION, ANSWER

	}

	/** One message with its reply. {@code items} are the known items that the reply named, in its order. */
	public record Exchange(String request, String reply, List<KnownItem> items) {
	}

	/** One message with its reply, before its sources have labels. */
	public record Past(String request, String reply, List<Evidence> evidence) {
	}

	/**
	 * Gives every email and event one label, also when several replies named it. Only the newest {@value #MAX_ITEMS} get one.
	 * {@code past} is sorted from oldest to newest.
	 */
	public static ConversationContext of(List<Past> past, LastReply lastReply, ZoneId zone) {
		Set<String> kept = new HashSet<>();
		for (Past exchange : past.reversed()) {
			exchange.evidence().stream().map(Evidence::getSourceId).filter(id -> kept.contains(id) || kept.size() < MAX_ITEMS)
				.forEach(kept::add);
		}
		Map<String, KnownItem> items = new LinkedHashMap<>();
		Map<String, Evidence> newest = new LinkedHashMap<>();
		past.stream().flatMap(exchange -> exchange.evidence().stream()).filter(evidence -> kept.contains(evidence.getSourceId()))
			.forEach(evidence -> newest.merge(evidence.getSourceId(), evidence,
					(one, other) -> other.getRetrievedAt().isBefore(one.getRetrievedAt()) ? one : other));
		newest.forEach((id, evidence) -> {
			String label = "S" + (items.size() + 1);
			String line = label + " " + FoundEntries.ofKnown(List.of(evidence), zone).sourceLine(id);
			items.put(id, new KnownItem(label, evidence, line));
		});
		List<Exchange> exchanges = new ArrayList<>();
		for (Past exchange : past) {
			exchanges.add(new Exchange(exchange.request(), exchange.reply(),
					exchange.evidence().stream().map(Evidence::getSourceId).filter(items::containsKey).map(items::get).toList()));
		}
		return new ConversationContext(List.copyOf(exchanges), List.copyOf(items.values()), lastReply);
	}

	/** The exchanges as text for a prompt, or "none". Below each reply stand its sources. */
	public String messages() {
		return text(exchange -> exchange.items().isEmpty() ? ""
				: exchange.items()
					.stream()
					.map(item -> item.line().substring(item.label().length() + 1))
					.collect(Collectors.joining("\n  - ", "\n  Sources:\n  - ", "")));
	}

	/** The same, and below each reply the labels of the emails and events that it named. */
	public String messagesWithItems() {
		return text(exchange -> exchange.items().isEmpty() ? ""
				: exchange.items().stream().map(KnownItem::line).collect(Collectors.joining("\n  ", "\nItems: ", "")));
	}

	private String text(Function<Exchange, String> end) {
		return exchanges.isEmpty() ? NONE : exchanges.stream()
			.map(exchange -> "User: " + indent(exchange.request()) + "\nAssistant: " + indent(exchange.reply())
					+ end.apply(exchange))
			.collect(Collectors.joining("\n"));
	}

	/** So that no line inside a message can look like the start of another one. */
	private static String indent(String text) {
		return text.strip().replaceAll("\\R", "\n  ");
	}

	/** The items with these labels. Unknown labels are left out. */
	public List<KnownItem> find(Collection<String> labels) {
		return items.stream().filter(item -> labels.contains(item.label())).toList();
	}

	/** The items of the last reply, in its order. */
	public List<KnownItem> lastItems() {
		return exchanges.isEmpty() ? List.of() : exchanges.getLast().items();
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "ConversationContext[" + exchanges.size() + " exchanges, " + items.size() + " items]";
	}

}
