package com.claudeduet.live;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.claudeduet.connectors.EvidenceRecord;
import com.claudeduet.connectors.calendar.CalendarConnector;
import com.claudeduet.connectors.calendar.CalendarRange;
import com.claudeduet.connectors.gmail.GmailConnector;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.conversation.ConversationService;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.OAuthCredentialRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.SpanRepository;
import com.claudeduet.routing.RunService.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Rows 7 to 9 of the quickstart with the real model and the mailbox that is connected in the local database. Off by
 * default. The conversations are saved as in the app, so the user can read the answers in the chat. It prints only paths,
 * reasons and counts: never a question about private things, a reply, a subject or a sender.
 */
@Tag("live")
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class LiveMailboxTests {

	@Autowired
	private ConversationService conversations;

	@Autowired
	private EvidenceRepository evidence;

	@Autowired
	private SpanRepository spans;

	@Autowired
	private OAuthCredentialRepository connections;

	@Autowired
	private GmailConnector gmail;

	@Autowired
	private CalendarConnector calendar;

	private UUID user;

	@BeforeEach
	void connectedUser() {
		List<UUID> users = connections.findAll().stream().map(connection -> connection.getUserId()).toList();
		assertTrue(users.size() == 1, "Start the app and sign in with Google first");
		user = users.getFirst();
	}

	@Test
	void opensTheEmailOfTheLastAnswer() {
		Run first = ask("row 7, first message", "What is my latest email?", null);
		Run second = ask("row 7, second message", "What does that email say?", first.getConversationId());

		assertTrue(sources(first).size() == 1, "The first answer does not name one email");
		assertTrue(sources(second).stream().map(Evidence::getSourceId).toList()
			.equals(sources(first).stream().map(Evidence::getSourceId).toList()), "Not the same email");
		assertTrue(tools(second).contains("gmail_get_message"), "The email was not opened");
		assertTrue(second.getStatus() == Run.Status.COMPLETED, "Not completed");
	}

	/** The question comes from the command line, because it is private: -Dlive.question="..." */
	@Test
	@EnabledIfSystemProperty(named = "live.question", matches = ".+")
	void answersAQuestionFromTheTextOfAnEmail() {
		Run run = ask("row 8", System.getProperty("live.question"), null);

		assertTrue(run.getStatus() == Run.Status.COMPLETED, "Not completed");
		assertTrue("NOT_FOUND".equals(run.getStopReason()) || !sources(run).isEmpty(), "An answer without a source");
	}

	@Test
	void explainsAMeetingWithItsEmail() {
		Instant now = Instant.now();
		List<EvidenceRecord> events = calendar
			.list(user, CalendarRange.of(now.minus(Duration.ofDays(20)), now.plus(Duration.ofDays(10)), now), 20)
			.records();
		String title = events.stream()
			.map(event -> String.valueOf(event.metadata().get("title")))
			.filter(name -> name.length() > 3 && !name.equals("null"))
			.distinct()
			.filter(name -> !gmail.search(user, GmailQuery.of(name, null, null, now.minus(Duration.ofDays(60)), null, false, now), 1)
				.records()
				.isEmpty())
			.findFirst()
			.orElse(null);
		System.out.println("Live mailbox, row 9: events " + events.size() + ", one of them also in an email: " + (title != null));
		if (title == null) {
			return;
		}
		Run run = ask("row 9", "Why was my meeting \"" + title + "\" postponed?", null);

		assertTrue(run.getStatus() != Run.Status.FAILED, "Failed");
		assertTrue("NOT_FOUND".equals(run.getStopReason()) || !sources(run).isEmpty(), "An answer without a source");
	}

	private Run ask(String name, String request, UUID conversation) {
		long start = System.nanoTime();
		Result result = conversations.send(user, request, conversation);
		Run run = result.run();
		List<Evidence> named = sources(run);
		System.out.println("Live mailbox, " + name + ": " + ((result.route() != null) ? result.route().getSelectedPattern() : "no path")
				+ ", " + run.getStatus() + " " + run.getStopReason() + ", tools " + tools(run) + ", sources "
				+ named.stream().map(Evidence::getSourceType).toList() + ", tokens " + run.getTokens() + ", cost " + run.getCost()
				+ ", seconds " + Duration.ofNanos(System.nanoTime() - start).toSeconds() + ", " + support(request, run, named));
		return run;
	}

	private List<Evidence> sources(Run run) {
		return evidence.findByKeyRunIdInOrderByKeyPosition(List.of(run.getId()));
	}

	private List<String> tools(Run run) {
		return spans.findByRunIdOrderByCreatedAt(run.getId())
			.stream()
			.filter(span -> span.getDecision() != null)
			.map(span -> span.getName() + ((span.getErrorCode() != null) ? "=" + span.getErrorCode() : ""))
			.toList();
	}

	/** How many names and numbers of the answer stand in the emails that it names. A hint, not a proof. */
	private String support(String request, Run run, List<Evidence> named) {
		String text = named.stream()
			.filter(entry -> entry.getProviderId() != null && entry.getSubject() != null)
			.map(entry -> gmail.get(user, entry.getProviderId()).records().getFirst())
			.map(email -> email.excerpt() + " " + email.metadata())
			.collect(Collectors.joining(" "))
			.toLowerCase(Locale.ROOT);
		String answer = String.valueOf(run.getReply()).split("\n\nSources:")[0];
		Set<String> special = Arrays.stream(answer.split("[^\\p{L}\\p{N}_@.-]+"))
			.map(word -> word.replaceAll("^[.@-]+|[.@-]+$", ""))
			.filter(word -> word.length() > 2 && word.matches(".*[\\p{N}\\p{Lu}_@].*") && !request.contains(word))
			.map(word -> word.toLowerCase(Locale.ROOT))
			.collect(Collectors.toSet());
		return "names and numbers found in the emails " + special.stream().filter(text::contains).count() + " of " + special.size();
	}

}
