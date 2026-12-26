package com.claudeduet.live;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.claudeduet.connectors.EvidenceRecord;
import com.claudeduet.connectors.ReadResult;
import com.claudeduet.connectors.gmail.GmailConnector;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.persistence.OAuthCredentialRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reads the mailbox that is connected in the local database. Off by default. It prints counts only, and its checks never
 * put content into a message, because a failed test is printed too.
 */
@Tag("live")
@SpringBootTest
class LiveGmailTests {

	@Autowired
	private GmailConnector gmail;

	@Autowired
	private OAuthCredentialRepository connections;

	@Test
	void readsTheConnectedMailbox() {
		List<UUID> users = connections.findAll().stream().map(connection -> connection.getUserId()).toList();
		assertTrue(users.size() == 1, "Start the app and sign in with Google first");
		Instant now = Instant.now();

		ReadResult found = gmail.search(users.getFirst(),
				GmailQuery.of(null, null, null, now.minus(Duration.ofDays(30)), null, false, now), 3);
		System.out.println("Live Gmail: found " + found.records().size() + ", more available: " + found.moreAvailable());
		assertTrue(!found.records().isEmpty(), "No email in the last 30 days");

		EvidenceRecord first = found.records().getFirst();
		EvidenceRecord opened = gmail.get(users.getFirst(), first.providerId()).records().getFirst();
		System.out.println("Live Gmail: opened 1, characters: " + opened.excerpt().length() + ", missing fields: "
				+ opened.missingFields().size());
		assertTrue(opened.sourceId().equals(first.sourceId()), "Another message was opened");
	}

}
