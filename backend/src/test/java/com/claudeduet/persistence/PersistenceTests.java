package com.claudeduet.persistence;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

	private static KeptEmail email(AppUser user) {
		return new KeptEmail(user.getId(), "m1", "t1", null, null, Instant.now(), new byte[] { 1 }, null, false);
	}

}
