package com.claudeduet.approval;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.common.UserClock;
import com.claudeduet.mcp.ToolExecutor;
import com.claudeduet.mcp.ToolResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** Reads what is in the calendar around a proposed event. Half a list is no list, because the same meeting could be missing. */
@Component
public class EventCalendar {

	private final ToolExecutor tools;

	private final ZoneId zone;

	EventCalendar(ToolExecutor tools, @Value("${app.time-zone}") String zone) {
		this.tools = tools;
		this.zone = UserClock.of(zone).getZone();
	}

	/** The time zone of the user, which every proposed event has. */
	public ZoneId zone() {
		return zone;
	}

	/** Events of the whole day of {@code start}, and until {@code end}. Empty when the calendar gives no complete answer. */
	public Optional<List<Busy>> around(UUID runId, LocalDateTime start, LocalDateTime end) {
		LocalDateTime midnight = start.toLocalDate().plusDays(1).atStartOfDay();
		ToolResult result = tools.listEvents(runId, start.toLocalDate().atStartOfDay(zone).toOffsetDateTime(),
				(end.isAfter(midnight) ? end : midnight).atZone(zone).toOffsetDateTime());
		if (result.error() || result.content().path("more_available").asBoolean()) {
			return Optional.empty();
		}
		List<Busy> events = new ArrayList<>();
		for (JsonNode record : result.content().path("records")) {
			busy(record.path("metadata")).ifPresent(events::add);
		}
		return Optional.of(events);
	}

	/** An event without a start cannot be compared. */
	private Optional<Busy> busy(JsonNode event) {
		boolean allDay = event.path("all_day").asBoolean();
		try {
			LocalDateTime start = time(event.path("start").asString(""), allDay);
			String end = event.path("end").asString("");
			return Optional.of(new Busy(event.path("title").asString(""), start, end.isEmpty() ? start : time(end, allDay), allDay));
		}
		catch (DateTimeException ex) {
			return Optional.empty();
		}
	}

	private LocalDateTime time(String text, boolean allDay) {
		return allDay ? LocalDate.parse(text).atStartOfDay() : OffsetDateTime.parse(text).atZoneSameInstant(zone).toLocalDateTime();
	}

}
