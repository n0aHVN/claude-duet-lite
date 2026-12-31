package com.claudeduet.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.claudeduet.persistence.FoundEmail.Status;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/** Startup itself checks that the entities match the migration (ddl-auto=validate). */
class PersistenceTests extends IntegrationTest {

	@Autowired
	private AppUserRepository users;

	@Autowired
	private OAuthCredentialRepository credentials;

	@Autowired
	private RunRepository runs;

	@Autowired
	private SpanRepository spans;

	@Autowired
	private RouteDecisionRepository routes;

	@Autowired
	private ConversationRepository conversations;

	@Autowired
	private EvidenceRepository evidence;

	@Autowired
	private KeptEmailRepository emails;

	@Autowired
	private EmailWatchStateRepository watch;

	@Autowired
	private FoundEmailRepository found;

	@Test
	void databaseRefusesASecondConnection() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		AppUser ben = users.save(new AppUser("b", "ben@example.com"));
		credentials.saveAndFlush(new OAuthCredential(anna.getId(), new byte[] { 1 }, Set.of("openid")));

		assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> credentials
			.saveAndFlush(new OAuthCredential(ben.getId(), new byte[] { 2 }, Set.of("openid"))));
	}

	@Test
	void deletingARunDeletesItsSpans() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run run = runs.save(new Run(anna.getId(), "Prepare my brief"));
		spans.save(new Span(run.getId(), "TOOL", "gmail_search_messages", Map.of("max_results", 10),
				Span.Decision.ALLOW, "OK", null, 12));

		assertThat(spans.findByRunIdOrderByCreatedAt(run.getId())).singleElement()
			.satisfies((span) -> assertThat(span.getSanitizedArgs()).isEqualTo(Map.of("max_results", 10)));

		runs.deleteById(run.getId());

		assertThat(count("span")).isZero();
	}

	@Test
	void deletingARunDeletesItsRouteAndUnlinksItsFollowUp() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run first = runs.save(new Run(anna.getId(), "Why was it moved?"));
		routes.save(new RouteDecision(first.getId(), RoutePattern.SINGLE_AGENT, RoutePattern.CLARIFY, null, 0.5,
				"Confidence 0.5 is below 0.7"));
		Run second = runs.save(new Run(anna.getId(), "The Alpha one", null, first.getId()));

		runs.deleteById(first.getId());

		assertThat(count("route_decision")).isZero();
		assertThat(runs.findById(second.getId()).orElseThrow().getPreviousRunId()).isNull();
	}

	@Test
	void databaseRefusesAWorkflowRouteWithoutAWorkflow() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run run = runs.save(new Run(anna.getId(), "Prepare my brief"));

		assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> routes.saveAndFlush(
				new RouteDecision(run.getId(), RoutePattern.WORKFLOW, RoutePattern.WORKFLOW, null, 0.9, "Reason")));
	}

	@Test
	void deletingARunDeletesItsEvidence() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run run = runs.save(new Run(anna.getId(), "What is new?"));
		Instant read = Instant.parse("2026-12-25T09:00:00Z");
		evidence.saveAll(List.of(
				Evidence.event(run.getId(), 2, "e1", read, "Trip", Instant.parse("2026-12-25T00:00:00Z"),
						Instant.parse("2026-12-27T00:00:00Z"), true),
				Evidence.email(run.getId(), 1, "m1", read, "Lan <lan@example.com>", null, read)));

		List<Evidence> saved = evidence.findByKeyRunIdInOrderByKeyPosition(List.of(run.getId()));
		assertThat(saved).extracting(Evidence::getSourceId).containsExactly("gmail:m1", "calendar:e1");
		assertThat(saved.getFirst().getSubject()).isNull();
		assertThat(saved.getFirst().getRetrievedAt()).isEqualTo(read);
		assertThat(saved.getLast().getAllDay()).isTrue();

		runs.deleteById(run.getId());

		assertThat(count("evidence")).isZero();
	}

	@Test
	void databaseRefusesEmailDetailsOnAnEvent() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run run = runs.save(new Run(anna.getId(), "What is new?"));

		assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> jdbc.update("""
				INSERT INTO evidence (run_id, position, source_id, source_type, provider_id, retrieved_at, sender)
				VALUES (?, 1, 'calendar:e1', 'CALENDAR', 'e1', now(), 'Lan')""", run.getId()));
	}

	@Test
	void findsTheLatestConversationOfAUserOnly() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		AppUser ben = users.save(new AppUser("b", "ben@example.com"));
		Conversation first = conversations.save(new Conversation(anna.getId()));
		conversations.save(new Conversation(anna.getId()));
		conversations.save(new Conversation(ben.getId()));
		first.messageReceived();
		conversations.save(first);

		assertThat(conversations.findFirstByUserIdOrderByLastMessageAtDesc(anna.getId()).orElseThrow().getId())
			.isEqualTo(first.getId());
		assertThat(conversations.findByIdAndUserId(first.getId(), ben.getId())).isEmpty();
	}

	@Test
	void aRunEndsOnlyOnce() {
		Run run = new Run(null, "Prepare my brief");
		run.end(Run.Status.COMPLETED, "DECLINED", "No");

		assertThat(run.getFinishedAt()).isNotNull();
		assertThatExceptionOfType(IllegalStateException.class)
			.isThrownBy(() -> run.end(Run.Status.FAILED, "MODEL_FAILED", "Other"));
	}

	@Test
	void databaseRefusesTheSameEmailTwiceForOneUser() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		AppUser ben = users.save(new AppUser("b", "ben@example.com"));
		emails.save(email(anna));
		emails.save(email(ben));

		assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> emails.save(email(anna)));
	}

	@Test
	void databaseRefusesTheSameStepTwiceInOneRunOnly() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run first = runs.save(new Run(anna.getId(), "What is new?"));
		Run second = runs.save(new Run(anna.getId(), "What is new?"));
		String insert = "INSERT INTO run_step (run_id, step_key, kind, status, created_at)"
				+ " VALUES (?, 'create-event', 'CHANGE', 'STARTED', now())";
		jdbc.update(insert, first.getId());

		assertThatExceptionOfType(DataIntegrityViolationException.class)
			.isThrownBy(() -> jdbc.update(insert, first.getId()));
		assertThat(jdbc.update(insert, second.getId())).isEqualTo(1);
	}

	@Test
	void databaseRefusesHalfARanking() {
		emails.save(email(users.save(new AppUser("a", "anna@example.com"))));

		assertThatExceptionOfType(DataIntegrityViolationException.class)
			.isThrownBy(() -> jdbc.update("UPDATE email SET priority = 'HIGH'"));
	}

	@Test
	void databaseRefusesWrongEventsOfACard() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Run run = runs.save(new Run(anna.getId(), "Brief"));
		String approval = "INSERT INTO approval (id, run_id, user_id, action, fingerprint, state, created_at, expires_at, from_brief)"
				+ " VALUES (gen_random_uuid(), ?, ?, ?, repeat('a', 64), 'WAITING', now(), now() + interval '1 minute', true)";
		assertThatExceptionOfType(DataIntegrityViolationException.class).as("an email has no brief")
			.isThrownBy(() -> jdbc.update(approval, run.getId(), anna.getId(), "SEND_REPLY"));
		jdbc.update(approval, run.getId(), anna.getId(), "CHANGE_CALENDAR");
		String event = "INSERT INTO calendar_change (approval_id, position, source_message_id, encrypted_values, fingerprint, ticked, state, reason) SELECT id, ?, 'm1', 'x', repeat('a', 64), ?, ?, ? FROM approval";
		jdbc.update(event, 1, true, "PROPOSED", null);

		for (Object[] wrong : new Object[][] { { 1, true, "PROPOSED", null }, { 6, true, "PROPOSED", null },
				{ 2, true, "NOT_DONE", null }, { 2, true, "DONE", "REFUSED" }, { 2, false, "DONE", null } }) {
			assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() -> jdbc.update(event, wrong));
		}
		jdbc.update(event.replace("'m1'", "null"), 2, true, "PROPOSED", null);
		jdbc.update("UPDATE calendar_change SET kind = 'MOVE', event_id = 'e1', event_version = 'v1', state = 'NOT_DONE',"
				+ " reason = 'EVENT_CHANGED' WHERE position = 2");
		for (String wrong : List.of("kind = 'DELETE'", "kind = 'CREATE'", "event_id = NULL", "event_version = NULL")) {
			assertThatExceptionOfType(DataIntegrityViolationException.class).as(wrong)
				.isThrownBy(() -> jdbc.update("UPDATE calendar_change SET " + wrong + " WHERE position = 2"));
		}
		assertThatExceptionOfType(DataIntegrityViolationException.class).as("only events replace a certain card")
			.isThrownBy(() -> jdbc.update("UPDATE approval SET action = 'SEND_REPLY', replaces_id = id"));
		runs.deleteById(run.getId());
		assertThat(count("calendar_change")).isZero();
	}

	@Test
	void aRunHasARequestOrAKeyAndEachKeyOnce() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		AppUser ben = users.save(new AppUser("b", "ben@example.com"));
		Run check = runs.save(Run.ofWatch(anna.getId(), "email-check:1"));
		runs.save(Run.ofWatch(ben.getId(), "email-check:1"));
		Run request = runs.save(new Run(anna.getId(), "What is new?"));

		assertThat(runs.findById(check.getId()).orElseThrow().getRequest()).isNull();
		assertThatExceptionOfType(DataIntegrityViolationException.class).as("same key")
			.isThrownBy(() -> runs.saveAndFlush(Run.ofWatch(anna.getId(), "email-check:1")));
		assertThatExceptionOfType(DataIntegrityViolationException.class).as("neither request nor key")
			.isThrownBy(() -> runs.saveAndFlush(new Run(anna.getId(), null)));
		for (String wrong : List.of("schedule_key = 'x'", "read_at = now()")) {
			assertThatExceptionOfType(DataIntegrityViolationException.class).as(wrong)
				.isThrownBy(() -> jdbc.update("UPDATE run SET " + wrong + " WHERE id = ?", request.getId()));
		}
	}

	@Test
	void aRunOfTheWatchJoinsAConversationOnce() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Conversation chat = conversations.save(new Conversation(anna.getId()));
		Run check = runs.save(Run.ofWatch(anna.getId(), "email-check:1"));
		check.intoConversation(chat.getId());
		check.end(Run.Status.COMPLETED, "URGENT_EMAIL", "Urgent");
		runs.save(check);

		Run saved = runs.findById(check.getId()).orElseThrow();
		assertThat(saved.getConversationId()).isEqualTo(chat.getId());
		assertThat(saved.getSentAt()).isEqualTo(saved.getFinishedAt());
		assertThatExceptionOfType(IllegalStateException.class).isThrownBy(() -> saved.intoConversation(chat.getId()));
		assertThatExceptionOfType(IllegalStateException.class)
			.isThrownBy(() -> new Run(anna.getId(), "What is new?").intoConversation(chat.getId()));
	}

	@Test
	void theWatchListsAnEmailOnceAndCountsFailedRankings() {
		AppUser anna = users.save(new AppUser("a", "anna@example.com"));
		Instant now = Instant.parse("2026-12-30T09:00:00Z");
		assertThat(found.add(anna.getId(), "m1", null, now, false)).as("no state, so disconnected").isZero();
		assertThat(watch.start(anna.getId(), now)).isEqualTo(1);
		assertThat(watch.start(anna.getId(), now.plusSeconds(60))).isZero();
		assertThat(watch.findById(anna.getId()).orElseThrow().getStartedAt()).isEqualTo(now);
		assertThat(found.add(anna.getId(), "m2", now, now, false)).isEqualTo(1);
		assertThat(found.add(anna.getId(), "m2", now, now, true)).isZero();
		assertThat(found.add(anna.getId(), "m1", now.minusSeconds(60), now, false)).isEqualTo(1);

		List<FoundEmail> open = found.findOf(anna.getId(), List.of(Status.NEW));
		assertThat(open).extracting(FoundEmail::getGmailMessageId).containsExactly("m1", "m2");
		List<UUID> first = List.of(open.getFirst().getId());
		for (Status after : List.of(Status.NEW, Status.NEW, Status.FAILED)) {
			assertThat(found.notRanked(first)).isEqualTo(1);
			assertThat(found.findById(first.getFirst()).orElseThrow().getStatus()).isEqualTo(after);
		}

		Run message = runs.save(Run.ofWatch(anna.getId(), "email-digest:1"));
		assertThat(found.done(first, message.getId(), now)).isEqualTo(1);
		assertThat(found.done(first, message.getId(), now)).isZero();
		runs.deleteById(message.getId());
		assertThat(found.findById(first.getFirst()).orElseThrow().getReportedRunId()).isNull();
		assertThat(found.deleteDoneBefore(anna.getId(), now.plusSeconds(1))).isEqualTo(1);
		for (String wrong : List.of("status = 'DONE'", "done_at = now()", "status = 'OTHER'", "attempts = 4")) {
			assertThatExceptionOfType(DataIntegrityViolationException.class).as(wrong)
				.isThrownBy(() -> jdbc.update("UPDATE email_triage SET " + wrong));
		}
	}

	private static KeptEmail email(AppUser user) {
		return new KeptEmail(user.getId(), "m1", "t1", null, null, Instant.now(), new byte[] { 1 }, null, false);
	}

}
