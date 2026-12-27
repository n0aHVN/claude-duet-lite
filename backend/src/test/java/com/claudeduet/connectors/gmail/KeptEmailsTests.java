package com.claudeduet.connectors.gmail;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.claudeduet.connectors.gmail.KeptEmails.Email;
import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

class KeptEmailsTests extends IntegrationTest {

	private static final String RUBRIC = "0123456789ab";

	@Autowired
	private KeptEmails kept;

	@Autowired
	private AppUserRepository users;

	private UUID anna;

	private UUID ben;

	@BeforeEach
	void addUsers() {
		anna = users.save(new AppUser("a", "anna@example.com")).getId();
		ben = users.save(new AppUser("b", "ben@example.com")).getId();
	}

	private static Email email(String text) {
		return new Email("m1", "t1", "Lan <lan@example.com>", "Alpha", Instant.parse("2026-12-26T01:00:00Z"),
				"secret preview", text, false);
	}

	private String stored(String column) {
		return new String(jdbc.queryForObject("SELECT " + column + " FROM email", byte[].class),
				StandardCharsets.ISO_8859_1);
	}

	@Test
	void keepsPreviewAndTextEncrypted() {
		kept.keep(anna, email("secret text"));

		assertThat(kept.find(anna, List.of("m1", "m2"))).containsOnlyKeys("m1").containsEntry("m1", email("secret text"));
		assertThat(stored("encrypted_preview")).doesNotContain("secret");
		assertThat(stored("encrypted_text")).doesNotContain("secret");
		assertThat(jdbc.queryForObject("SELECT expires_at FROM email", Instant.class)).isNull();
	}

	@Test
	void addsTheTextLaterAndNeverRemovesIt() {
		kept.keep(anna, email(null));
		assertThat(kept.find(anna, List.of("m1")).get("m1").text()).isNull();

		kept.keep(anna, email("text"));
		kept.keep(anna, email(null));

		assertThat(kept.find(anna, List.of("m1")).get("m1").text()).isEqualTo("text");
		assertThat(count("email")).isOne();
	}

	@Test
	void anEmailWithoutADateIsNotKept() {
		kept.keep(anna, new Email("m1", "t1", null, null, null, "", "text", false));

		assertThat(count("email")).isZero();
	}

	@Test
	void anotherUserFindsNothing() {
		kept.keep(anna, email("text"));
		kept.rank(anna, "m1", new Ranking(Priority.HIGH, "Deadline today", false, false, 0, 4), RUBRIC);

		assertThat(kept.find(ben, List.of("m1"))).isEmpty();
		assertThat(kept.rankings(ben, List.of("m1"), RUBRIC)).isEmpty();
		kept.delete(ben, "m1");
		assertThat(count("email")).isOne();
	}

	@Test
	void aRowThatCannotBeDecryptedCountsAsUnknown() {
		kept.keep(anna, email("text"));
		jdbc.update("UPDATE email SET encrypted_text = 'broken'::bytea");

		assertThat(kept.find(anna, List.of("m1"))).isEmpty();
		assertThat(count("email")).isZero();
	}

	@Test
	void aRankingHoldsForItsRubricOnly() {
		Ranking ranking = new Ranking(Priority.NORMAL, "Review next week", true, false, null, null);
		kept.keep(anna, email("text"));

		kept.rank(anna, "m1", ranking, RUBRIC);
		kept.rank(anna, "unknown", ranking, RUBRIC);

		assertThat(kept.rankings(anna, List.of("m1", "unknown"), RUBRIC)).containsOnlyKeys("m1").containsEntry("m1", ranking);
		assertThat(kept.rankings(anna, List.of("m1"), "another00000")).isEmpty();
	}

}
