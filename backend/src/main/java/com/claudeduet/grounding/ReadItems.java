package com.claudeduet.grounding;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.grounding.Passages.Passage;
import com.claudeduet.persistence.Evidence;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Every email and event that one run of the agent has seen, and those that the conversation already knows. Each one has
 * one label for the whole run. The model sees labels only, so it can neither invent nor miscopy an ID of Google.
 */
public final class ReadItems {

	private static final String EMAIL = "gmail:";

	private static final class Item {

		private final String label;

		private final String id;

		private FoundEntries entry;

		private boolean read;

		private boolean opened;

		/** The text of an opened email. */
		private String text;

		private boolean truncated;

		private Item(String label, String id) {
			this.label = label;
			this.id = id;
		}

	}

	/** {@code somethingNew} is true for an item that this run had not seen, and for an email opened for the first time. */
	public record Added(ArrayNode items, boolean somethingNew) {
	}

	private final Map<String, Item> byId = new LinkedHashMap<>();

	private final Map<String, Item> byLabel = new LinkedHashMap<>();

	private int news;

	private final ZoneId zone;

	/** {@code known} are the saved details of the conversation by label: S1, S2 and so on without a gap. */
	public ReadItems(Map<String, Evidence> known, ZoneId zone) {
		this.zone = zone;
		known.forEach((label, evidence) -> item(evidence.getSourceId(), label).entry = FoundEntries.ofKnown(List.of(evidence),
				zone));
	}

	private Item item(String id, String label) {
		Item item = new Item(label, id);
		byId.put(id, item);
		byLabel.put(label, item);
		return item;
	}

	/** How many reads so far showed an item, or the text of an email, that was not known before. */
	public int news() {
		return news;
	}

	/** Takes over the content of a tool result without an error. {@code opened} means that an email was opened. */
	public Added add(JsonNode content, boolean opened) {
		ArrayNode items = JsonMapper.shared().createArrayNode();
		boolean somethingNew = false;
		for (JsonNode record : content.path("records")) {
			String id = record.path("source_id").asString();
			Item item = byId.containsKey(id) ? byId.get(id) : item(id, "S" + (byId.size() + 1));
			somethingNew |= !item.read || (opened && !item.opened);
			ObjectNode one = JsonMapper.shared().createObjectNode();
			one.putArray("records").add(record);
			item.entry = FoundEntries.of(one, zone);
			item.read = true;
			item.opened |= opened;
			items.add(forModel(item, record));
			if (opened) {
				item.truncated = record.path("truncated").asBoolean();
				item.text = record.path("excerpt").asString("");
			}
		}
		news += somethingNew ? 1 : 0;
		return new Added(items, somethingNew);
	}

	private static ObjectNode forModel(Item item, JsonNode record) {
		ObjectNode entry = item.entry.entry(item.id);
		entry.remove("id");
		ObjectNode result = JsonMapper.shared().createObjectNode();
		result.put("label", item.label);
		result.setAll(entry);
		if (record.has("truncated")) {
			result.set("truncated", record.path("truncated"));
		}
		return result;
	}

	/**
	 * Everything that was read, for a prompt that shows all of it each time.
	 * @param characters how much of the text of an opened email is shown at most
	 */
	public ArrayNode view(int characters) {
		ArrayNode all = JsonMapper.shared().createArrayNode();
		for (Item item : byId.values()) {
			if (!item.read) {
				continue;
			}
			ObjectNode entry = item.entry.entry(item.id);
			entry.remove("id");
			ObjectNode one = JsonMapper.shared().createObjectNode();
			one.put("label", item.label);
			one.setAll(entry);
			if (item.opened) {
				boolean cut = item.text.length() > characters;
				one.put("excerpt", cut ? item.text.substring(0, characters) : item.text);
				one.put("opened", true);
				one.put("truncated", cut || item.truncated);
			}
			all.add(one);
		}
		return all;
	}

	/** The ID of an email at Google. Empty for an unknown label and for an event. */
	public Optional<String> emailId(String label) {
		return Optional.ofNullable(byLabel.get(label))
			.filter(item -> item.id.startsWith(EMAIL))
			.map(item -> item.id.substring(EMAIL.length()));
	}

	/** Every item with its label and details, without its text. */
	public ArrayNode overview() {
		ArrayNode all = JsonMapper.shared().createArrayNode();
		for (Item item : byId.values()) {
			ObjectNode entry = item.entry.entry(item.id);
			entry.remove(List.of("id", "excerpt", "missing_fields"));
			ObjectNode one = JsonMapper.shared().createObjectNode();
			one.put("label", item.label);
			one.setAll(entry);
			all.add(one);
		}
		return all;
	}

	/** One item with its details, without its label and its text. */
	public ObjectNode details(String label) {
		Item item = byLabel.get(label);
		ObjectNode entry = item.entry.entry(item.id);
		entry.remove(List.of("id", "excerpt", "missing_fields"));
		return entry;
	}

	/** One detail that not every item has, such as the time of the last change of an event. */
	public Optional<String> detail(String label, String name) {
		ObjectNode details = details(label);
		return details.has(name) ? Optional.of(details.path(name).asString()) : Optional.empty();
	}

	/** The source IDs by label. */
	public Map<String, String> ids() {
		Map<String, String> ids = new LinkedHashMap<>();
		byId.values().forEach(item -> ids.put(item.label, item.id));
		return ids;
	}

	/** Everything that an answer may name as its source. */
	public Set<String> labels() {
		return Set.copyOf(byLabel.keySet());
	}

	/** What this run has read itself, opened emails first. */
	public List<String> readLabels() {
		List<Item> read = new ArrayList<>(byId.values().stream().filter(item -> item.read && item.opened).toList());
		byId.values().stream().filter(item -> item.read && !item.opened).forEach(read::add);
		return read.stream().map(item -> item.label).toList();
	}

	public int count(SourceType source) {
		String prefix = source.name().toLowerCase(Locale.ROOT) + ":";
		return (int) byId.values().stream().filter(item -> item.read && item.id.startsWith(prefix)).count();
	}

	public int openedEmails() {
		return (int) byId.values().stream().filter(item -> item.opened).count();
	}

	/** Whether an opened email was longer than what was read. */
	public boolean anyTruncated() {
		return byId.values().stream().anyMatch(item -> item.truncated);
	}

	/** Whether the answer can be proven with words of this item. A preview and an event have no such words. */
	public boolean isOpened(String label) {
		return byLabel.containsKey(label) && byLabel.get(label).opened;
	}

	/** Where the copied words are in the text of an opened email. */
	public Optional<Passage> find(String label, String quote) {
		return isOpened(label) ? Passages.find(quote, byLabel.get(label).text) : Optional.empty();
	}

	/** One row for each label, in the same order. Each label must be one of {@link #labels()}. */
	public List<Evidence> evidence(UUID runId, Collection<String> labels) {
		List<Item> items = labels.stream().distinct().map(byLabel::get).toList();
		return IntStream.range(0, items.size())
			.mapToObj(i -> items.get(i).entry.evidence(runId, i + 1, items.get(i).id))
			.toList();
	}

	/** One row at a place that the caller chooses, for an answer with sources of several workers. */
	public Evidence evidence(UUID runId, int position, String label) {
		Item item = byLabel.get(label);
		return item.entry.evidence(runId, position, item.id);
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "ReadItems[" + byId.size() + "]";
	}

}
