package com.claudeduet.live;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.claudeduet.connectors.ReadResult;
import com.claudeduet.connectors.calendar.CalendarConnector;
import com.claudeduet.connectors.calendar.CalendarRange;
import com.claudeduet.persistence.OAuthCredentialRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reads the calendar that is connected in the local database. Off by default. It prints counts only, and its checks never
 * put content into a message, because a failed test is printed too.
 */
@Tag("live")
@SpringBootTest
class LiveCalendarTests {

	@Autowired
	private CalendarConnector calendar;

	@Autowired
	private OAuthCredentialRepository connections;

	@Test
	void readsTheConnectedCalendar() {
		List<UUID> users = connections.findAll().stream().map(connection -> connection.getUserId()).toList();
		assertTrue(users.size() == 1, "Start the app and sign in with Google first");
		Instant now = Instant.now();

		ReadResult found = calendar.list(users.getFirst(),
				CalendarRange.of(now.minus(Duration.ofDays(30)), now.plus(Duration.ofDays(30)), now), 5);
		System.out.println("Live Calendar: found " + found.records().size() + ", more available: " + found.moreAvailable()
				+ ", missing fields: " + found.records().stream().mapToInt(record -> record.missingFields().size()).sum());
		assertTrue(!found.records().isEmpty(), "No event from 30 days ago to 30 days ahead");
	}

}
