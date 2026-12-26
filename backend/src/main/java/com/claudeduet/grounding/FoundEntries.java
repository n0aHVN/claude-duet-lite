package com.claudeduet.grounding;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The emails or events that one tool call found. The model gets them as data, and the program writes the source lines
 * from them. All times are in the user's time zone.
 */
public final class FoundEntries {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** By source ID, in the order of the result. */
	private final Map<String, ObjectNode> entries = new LinkedHashMap<>();

	private final boolean moreAvailable;

	private FoundEntries(JsonNode content, ZoneId zone) {
		for (JsonNode record : content.path("records")) {
			ObjectNode entry = JsonMapper.shared().createObjectNode();
			entry.set("id", record.path("source_id"));
			record.path("metadata").propertyStream().forEach(field -> entry.set(field.getKey(), field.getValue()));
			for (String name : List.of("date", "start", "end")) {
				if (entry.has(name)) {
					entry.put(name, local(entry.path(name).asString(), zone));
				}
			}
			// The times are not in this zone any more
			entry.remove("time_zone");
			lastDay(entry);
			entry.set("excerpt", record.path("excerpt"));
			entry.set("missing_fields", record.path("missing_fields"));
			entries.put(record.path("source_id").asString(), entry);
		}
		this.moreAvailable = content.path("more_available").asBoolean();
	}

	/** {@code content} is the content of a tool result without an error. */
	public static FoundEntries of(JsonNode content, ZoneId zone) {
		return new FoundEntries(content, zone);
	}

	public int size() {
		return entries.size();
	}

	/** Whether the source has more matches than the call asked for. */
	public boolean moreAvailable() {
		return moreAvailable;
	}

	public Set<String> ids() {
		return Collections.unmodifiableSet(entries.keySet());
	}

	/** JSON, so that text inside an entry cannot look like another entry. */
	public String forModel() {
		return JsonMapper.shared().valueToTree(new ArrayList<>(entries.values())).toPrettyString();
	}

	/** One line of plain text that names the entry. {@code id} must be one of {@link #ids()}. */
	public String sourceLine(String id) {
		ObjectNode entry = entries.get(id);
		if (id.startsWith("gmail:")) {
			return "Email from " + text(entry, "sender", "unknown sender") + ", " + quoted(entry, "subject") + ", "
					+ text(entry, "date", "no date");
		}
		return "Event " + quoted(entry, "title") + ", " + text(entry, "start", "no start");
	}

	private static String quoted(ObjectNode entry, String name) {
		return entry.has(name) ? '"' + entry.path(name).asString() + '"' : "no " + name;
	}

	private static String text(ObjectNode entry, String name, String missing) {
		return entry.has(name) ? entry.path(name).asString() : missing;
	}

	/** Anything that is not a time with an offset stays as it is, such as the date of a whole day. */
	private static String local(String value, ZoneId zone) {
		try {
			return TIME.format(OffsetDateTime.parse(value).atZoneSameInstant(zone));
		}
		catch (DateTimeException ex) {
			return value;
		}
	}

	/** Google ends an event of whole days on the day after it, which reads like one day too many. */
	private static void lastDay(ObjectNode entry) {
		if (entry.path("all_day").asBoolean() && entry.has("end")) {
			entry.put("end", LocalDate.parse(entry.path("end").asString()).minusDays(1).toString());
		}
	}

	/** Without content, so that a log line reveals nothing. */
	@Override
	public String toString() {
		return "FoundEntries[" + size() + "]";
	}

}
