package com.claudeduet.connectors.calendar;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.EvidenceRecord;
import com.claudeduet.connectors.GoogleCalls;
import com.claudeduet.connectors.GoogleCalls.Session;
import com.claudeduet.connectors.HtmlText;
import com.claudeduet.connectors.ReadResult;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.security.GoogleConnectionService;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.DateTime;
import com.google.api.services.calendar.Calendar;
import com.google.api.services.calendar.CalendarRequest;
import com.google.api.services.calendar.model.Event;
import com.google.api.services.calendar.model.EventAttendee;
import com.google.api.services.calendar.model.EventDateTime;
import com.google.api.services.calendar.model.Events;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Lists the events of the connected user's main calendar, creates one that the user approved, and moves one to an approved
 * time. It has no way to invite people, and it cannot delete anything or change another field.
 */
@Component
public class CalendarConnector {

	public static final int MAX_RESULTS = 20;

	private static final int MAX_ATTENDEES = 20;

	/** Google may answer with fewer events than requested, or none, and a page token. */
	private static final int MAX_PAGES = 5;

	private static final String FIELDS = "items(id,status,summary,description,location,start,end,endTimeUnspecified,updated,"
			+ "attendees(displayName,email,resource),attendeesOmitted),nextPageToken,timeZone";

	private static final String FOUND_FIELDS = "id,status,etag,start,end,creator(self),attendees(self),attendeesOmitted,recurrence,"
			+ "recurringEventId";

	private final GoogleCalls calls;

	private final Calendar calendar;

	public CalendarConnector(GoogleCalls calls, @Value("${app.google.calendar-url}") String url) {
		this.calls = calls;
		this.calendar = new Calendar.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance(), null)
			.setRootUrl(url)
			.setApplicationName("claude-duet-lite")
			.build();
	}

	/** Earliest first. Each date of a recurring event is an event of its own; cancelled ones are left out. */
	public ReadResult list(UUID userId, CalendarRange range, int maxResults) {
		return search(userId, null, range, maxResults);
	}

	/** The same, only with events that have all of these words. {@code keywords} can be null. */
	public ReadResult search(UUID userId, String keywords, CalendarRange range, int maxResults) {
		if (maxResults < 1 || maxResults > MAX_RESULTS) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, SourceType.CALENDAR,
					"max_results must be 1 to " + MAX_RESULTS);
		}
		return calls.read(userId, SourceType.CALENDAR, GoogleConnectionService.CALENDAR_SCOPE, session -> {
			try {
				return list(session, keywords, range, maxResults);
			}
			catch (IOException ex) {
				// Building a request does not use the network, so this is a mistake in the program
				throw new UncheckedIOException(ex);
			}
		});
	}

	/**
	 * Creates one event, one time, and tells nobody. Google refuses a second event with the same approval and position.
	 * @throws ConnectorException {@code RESULT_UNKNOWN} when nobody knows whether it was created; see {@link #find}
	 */
	public void create(UUID userId, UUID approvalId, int position, NewEvent values) {
		Event event = new Event().setId(eventId(approvalId, position))
			.setSummary(values.title())
			.setStart(time(values.start()))
			.setEnd(time(values.end()))
			.setDescription(values.description());
		if (!values.location().isBlank()) {
			event.setLocation(values.location());
		}
		change(userId, () -> calendar.events().insert("primary", event).setSendUpdates("none").setFields("id"));
	}

	/**
	 * Gives one event another start and end, one time, and tells nobody. Google does it only while the event still has this
	 * version.
	 * @throws ConnectorException {@code CHANGED_MEANWHILE} when it has another one; {@code RESULT_UNKNOWN} when nobody knows
	 * whether it was moved
	 */
	public void move(UUID userId, String eventId, String version, ZonedDateTime start, ZonedDateTime end) {
		change(userId, () -> {
			Calendar.Events.Patch request = calendar.events()
				.patch("primary", eventId, new Event().setStart(time(start)).setEnd(time(end)))
				.setSendUpdates("none")
				.setFields("id");
			request.getRequestHeaders().setIfMatch(version);
			return request;
		});
	}

	/** Building a request does not use the network, so an {@link IOException} is a mistake in the program. */
	private interface Change {

		CalendarRequest<Event> request() throws IOException;

	}

	private void change(UUID userId, Change change) {
		calls.change(userId, SourceType.CALENDAR,
				Set.of(GoogleConnectionService.CALENDAR_WRITE_SCOPE, GoogleConnectionService.CALENDAR_SCOPE), session -> {
					try {
						return session.sendOnce(change.request());
					}
					catch (IOException ex) {
						throw new UncheckedIOException(ex);
					}
				});
	}

	/** Empty when the calendar has no event with this ID, or it was deleted. */
	public Optional<FoundEvent> find(UUID userId, String eventId) {
		return calls.read(userId, SourceType.CALENDAR, GoogleConnectionService.CALENDAR_SCOPE, session -> {
			try {
				Event found = session.send(calendar.events().get("primary", eventId).setFields(FOUND_FIELDS));
				return "cancelled".equals(found.getStatus()) ? Optional.empty() : Optional.of(found(found));
			}
			catch (ConnectorException ex) {
				if (ex.getCode() == Code.NOT_FOUND) {
					return Optional.empty();
				}
				throw ex;
			}
			catch (IOException ex) {
				throw new UncheckedIOException(ex);
			}
		});
	}

	private static FoundEvent found(Event event) {
		boolean guests = Boolean.TRUE.equals(event.getAttendeesOmitted()) || (event.getAttendees() != null
				&& event.getAttendees().stream().anyMatch(person -> !Boolean.TRUE.equals(person.getSelf())));
		return new FoundEvent(text(event.getEtag()), time(event.getStart()), time(event.getEnd()),
				event.getStart() != null && event.getStart().getDate() != null,
				event.getCreator() != null && Boolean.TRUE.equals(event.getCreator().getSelf()), guests,
				event.getRecurringEventId() != null || (event.getRecurrence() != null && !event.getRecurrence().isEmpty()));
	}

	/** The ID of the event that this place of a card creates. Google allows the letters a to v and digits. */
	public static String eventId(UUID approvalId, int position) {
		return "cdl" + approvalId.toString().replace("-", "") + position;
	}

	private static EventDateTime time(ZonedDateTime time) {
		return new EventDateTime()
			.setDateTime(new DateTime(time.toInstant().toEpochMilli(), time.getOffset().getTotalSeconds() / 60))
			.setTimeZone(time.getZone().getId());
	}

	private ReadResult list(Session session, String keywords, CalendarRange range, int maxResults) throws IOException {
		List<EvidenceRecord> records = new ArrayList<>();
		String nextPage = null;
		int pages = 0;
		do {
			Events found = session.send(calendar.events()
				.list("primary")
				.setQ(keywords)
				.setTimeMin(new DateTime(range.from().toEpochMilli(), 0))
				.setTimeMax(new DateTime(range.to().toEpochMilli(), 0))
				.setSingleEvents(true)
				.setOrderBy("startTime")
				.setMaxResults(maxResults - records.size())
				.setPageToken(nextPage)
				.setFields(FIELDS));
			List<Event> events = (found.getItems() != null) ? found.getItems() : List.of();
			events.stream()
				.filter(event -> !"cancelled".equals(event.getStatus()))
				.map(event -> record(event, found.getTimeZone()))
				.forEach(records::add);
			nextPage = found.getNextPageToken();
		}
		while (nextPage != null && records.size() < maxResults && ++pages < MAX_PAGES);
		if (nextPage != null && records.isEmpty()) {
			// "Nothing found" would be a guess
			throw new ConnectorException(Code.CONNECTOR_UNAVAILABLE, SourceType.CALENDAR,
					SourceType.CALENDAR.label() + " gave no complete answer. Try again later");
		}
		return ReadResult.of(records, nextPage != null);
	}

	private static EvidenceRecord record(Event event, String calendarZone) {
		Map<String, String> found = new LinkedHashMap<>();
		found.put("title", text(event.getSummary()));
		found.put("start", time(event.getStart()));
		// Google fills in an end for old programs also when the event has none
		found.put("end", Boolean.TRUE.equals(event.getEndTimeUnspecified()) ? "" : time(event.getEnd()));
		found.put("time_zone", zone(event.getStart(), calendarZone));
		found.put("excerpt", HtmlText.read(text(event.getDescription())));
		found.replaceAll((name, value) -> EvidenceRecord.cut(value));
		List<String> missing = new ArrayList<>(
				found.keySet().stream().filter(name -> found.get(name).isEmpty()).toList());
		found.keySet().removeAll(missing);
		String excerpt = found.containsKey("excerpt") ? found.remove("excerpt") : "";
		Map<String, Object> metadata = new LinkedHashMap<>(found);
		if (event.getStart() != null) {
			metadata.put("all_day", event.getStart().getDate() != null);
		}
		if (!text(event.getLocation()).isBlank()) {
			metadata.put("location", EvidenceRecord.cut(event.getLocation()));
		}
		if (event.getUpdated() != null) {
			// Google changes it also for small things, such as the answer of a guest
			metadata.put("updated", DateTimeFormatter.ISO_OFFSET_DATE_TIME
				.format(OffsetDateTime.parse(event.getUpdated().toStringRfc3339())));
		}
		addAttendees(event, metadata, missing);
		return EvidenceRecord.of(SourceType.CALENDAR, event.getId(), excerpt, metadata, missing);
	}

	/** People only, no rooms. */
	private static void addAttendees(Event event, Map<String, Object> metadata, List<String> missing) {
		List<EventAttendee> people = (event.getAttendees() == null) ? List.of()
				: event.getAttendees().stream().filter(person -> !Boolean.TRUE.equals(person.getResource())).toList();
		List<String> names = people.stream()
			.map(CalendarConnector::name)
			.filter(name -> !name.isEmpty())
			.limit(MAX_ATTENDEES)
			.toList();
		if (names.isEmpty()) {
			missing.add("attendees");
		}
		else {
			metadata.put("attendees", names);
		}
		if (Boolean.TRUE.equals(event.getAttendeesOmitted())) {
			// Google left some out, so the number is not known
			missing.add("attendee_count");
		}
		else if (!people.isEmpty()) {
			metadata.put("attendee_count", people.size());
		}
	}

	private static String name(EventAttendee person) {
		String name = EvidenceRecord.cut(text(person.getDisplayName()));
		String email = EvidenceRecord.cut(text(person.getEmail()));
		return (name.isEmpty() || email.isEmpty()) ? name + email : name + " <" + email + ">";
	}

	/** A date for an event of whole days, otherwise a time with its offset. The end is not part of the event. */
	private static String time(EventDateTime time) {
		if (time == null) {
			return "";
		}
		if (time.getDate() != null) {
			return time.getDate().toStringRfc3339();
		}
		return (time.getDateTime() == null) ? "" : DateTimeFormatter.ISO_OFFSET_DATE_TIME
			.format(OffsetDateTime.parse(time.getDateTime().toStringRfc3339()));
	}

	/** The event's own time zone, otherwise the calendar's. */
	private static String zone(EventDateTime start, String calendarZone) {
		return (start != null && start.getTimeZone() != null) ? start.getTimeZone() : text(calendarZone);
	}

	private static String text(String value) {
		return (value != null) ? value : "";
	}

}
