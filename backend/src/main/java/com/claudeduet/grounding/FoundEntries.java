package com.claudeduet.grounding;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.persistence.Evidence;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Emails or events that one tool call found, or that the conversation already knows. The model gets them as data, and the
 * program writes the source lines from them. All times are in the user's time zone.
 */
public final class FoundEntries {

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** Only in entries that were read for an earlier reply. */
	private static final String READ_AT = "read_at";

	/** By source ID, in the order of the result. */
	private final Map<String, ObjectNode> entries = new LinkedHashMap<>();

	/** The same entries as the tool gave them, with exact times. */
	private final Map<String, JsonNode> records = new LinkedHashMap<>();

	private final boolean moreAvailable;

	private FoundEntries(JsonNode content, boolean known, ZoneId zone) {
		for (JsonNode record : content.path("records")) {
			ObjectNode entry = JsonMapper.shared().createObjectNode();
			entry.set("id", record.path("source_id"));
			record.path("metadata").propertyStream().forEach(field -> entry.set(field.getKey(), field.getValue()));
			if (known) {
				entry.set(READ_AT, record.path("retrieved_at"));
			}
			for (String name : List.of("date", "start", "end", "updated", READ_AT)) {
				if (entry.has(name)) {
					entry.put(name, local(entry.path(name).asString(), zone));
				}
			}
			// The times are not in this zone any more
			entry.remove("time_zone");
			lastDay(entry);
			if (!known) {
				entry.set("excerpt", record.path("excerpt"));
			}
			entry.set("missing_fields", record.path("missing_fields"));
			String id = record.path("source_id").asString();
			entries.put(id, entry);
			records.put(id, record);
		}
		this.moreAvailable = content.path("more_available").asBoolean();
	}

	/** {@code content} is the content of a tool result without an error. */
	public static FoundEntries of(JsonNode content, ZoneId zone) {
		return new FoundEntries(content, false, zone);
	}

	/** Entries from saved details. They have no text, and their source lines say when they were read. */
	public static FoundEntries ofKnown(Collection<Evidence> known, ZoneId zone) {
		ObjectNode content = JsonMapper.shared().createObjectNode();
		ArrayNode records = content.putArray("records");
		known.forEach(evidence -> records.add(record(evidence)));
		return new FoundEntries(content, true, zone);
	}

	/** The line of a saved source. It says when the source was read when that was before {@code runStart}. */
	public static String sourceLine(Evidence evidence, Instant runStart, ZoneId zone) {
		if (evidence.getRetrievedAt().isBefore(runStart)) {
			return ofKnown(List.of(evidence), zone).sourceLine(evidence.getSourceId());
		}
		ObjectNode content = JsonMapper.shared().createObjectNode();
		content.putArray("records").add(record(evidence));
		return of(content, zone).sourceLine(evidence.getSourceId());
	}

	private static ObjectNode record(Evidence evidence) {
		Map<String, Object> found = new LinkedHashMap<>();
		if (evidence.getSourceType() == SourceType.GMAIL) {
			found.put("sender", evidence.getSender());
			found.put("subject", evidence.getSubject());
			found.put("date", evidence.getSentAt());
		}
		else {
			boolean allDay = Boolean.TRUE.equals(evidence.getAllDay());
			found.put("title", evidence.getTitle());
			found.put("start", allDay ? day(evidence.getStartsAt()) : evidence.getStartsAt());
			found.put("end", allDay ? day(evidence.getEndsAt()) : evidence.getEndsAt());
			found.put("all_day", evidence.getAllDay());
		}
		ObjectNode record = JsonMapper.shared().createObjectNode();
		record.put("source_id", evidence.getSourceId());
		record.put("retrieved_at", evidence.getRetrievedAt().toString());
		ObjectNode metadata = record.putObject("metadata");
		ArrayNode missing = record.putArray("missing_fields");
		found.forEach((name, value) -> {
			if (value == null) {
				missing.add(name);
			}
			else if (value instanceof Boolean flag) {
				metadata.put(name, flag);
			}
			else {
				metadata.put(name, value.toString());
			}
		});
		return record;
	}

	private static LocalDate day(Instant time) {
		return (time != null) ? time.atZone(ZoneOffset.UTC).toLocalDate() : null;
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
		return JsonMapper.shared().valueToTree(entries.keySet().stream().map(this::entry).toList()).toPrettyString();
	}

	/** A copy of one entry as the model sees it. */
	ObjectNode entry(String id) {
		ObjectNode entry = entries.get(id).deepCopy();
		for (String name : List.of("date", "start", "end")) {
			if (entry.has(name)) {
				entry.put(name, withWeekday(entry.path(name).asString()));
			}
		}
		return entry;
	}

	/** Models often get the weekday of a date wrong, so they are told. */
	private static String withWeekday(String time) {
		try {
			return time + " (" + LocalDate.parse(time.split(" ")[0]).getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
					+ ")";
		}
		catch (DateTimeException ex) {
			return time;
		}
	}

	/** One line of plain text that names the entry. {@code id} must be one of {@link #ids()}. */
	public String sourceLine(String id) {
		ObjectNode entry = entries.get(id);
		String read = entry.has(READ_AT) ? " (read " + entry.path(READ_AT).asString() + ")" : "";
		if (id.startsWith("gmail:")) {
			return "Email from " + text(entry, "sender", "unknown sender") + ", " + quoted(entry, "subject") + ", "
					+ text(entry, "date", "no date") + read;
		}
		return "Event " + quoted(entry, "title") + ", " + text(entry, "start", "no start") + read;
	}

	/** The row that remembers this entry for later questions, without its text. */
	public Evidence evidence(UUID runId, int position, String id) {
		JsonNode record = records.get(id);
		JsonNode metadata = record.path("metadata");
		String providerId = id.substring(id.indexOf(':') + 1);
		Instant readAt = Instant.parse(record.path("retrieved_at").asString());
		if (id.startsWith("gmail:")) {
			return Evidence.email(runId, position, providerId, readAt, value(metadata, "sender"),
					value(metadata, "subject"), instant(metadata, "date"));
		}
		return Evidence.event(runId, position, providerId, readAt, value(metadata, "title"),
				instant(metadata, "start"), instant(metadata, "end"),
				metadata.has("all_day") ? metadata.path("all_day").asBoolean() : null);
	}

	private static String value(JsonNode metadata, String name) {
		return metadata.has(name) ? metadata.path(name).asString() : null;
	}

	/** The date of a whole day becomes 00:00 UTC. Null when there is no time that can be read. */
	private static Instant instant(JsonNode metadata, String name) {
		String text = value(metadata, name);
		if (text == null) {
			return null;
		}
		try {
			return (text.length() == "yyyy-MM-dd".length()) ? LocalDate.parse(text).atStartOfDay(ZoneOffset.UTC).toInstant()
					: OffsetDateTime.parse(text).toInstant();
		}
		catch (DateTimeException ex) {
			return null;
		}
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
