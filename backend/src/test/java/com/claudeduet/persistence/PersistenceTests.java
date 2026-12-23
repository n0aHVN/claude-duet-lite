package com.claudeduet.persistence;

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

}
