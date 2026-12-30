package com.claudeduet.approval;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FingerprintTests {

	private static final UUID USER = UUID.randomUUID();

	private static final UUID RUN = UUID.randomUUID();

	private static final String BASE = Fingerprint.of(USER, RUN, "send", "m1", "lan@example.com", "Re: Alpha", "Yes");

	@Test
	void isTheSameForTheSameContent() {
		assertThat(Fingerprint.of(USER, RUN, "send", "m1", "lan@example.com", "Re: Alpha", "Yes")).isEqualTo(BASE)
			.matches("[0-9a-f]{64}");
	}

	@Test
	void eachPartCounts() {
		Set<String> values = new HashSet<>(Set.of(BASE,
				Fingerprint.of(UUID.randomUUID(), RUN, "send", "m1", "lan@example.com", "Re: Alpha", "Yes"),
				Fingerprint.of(USER, UUID.randomUUID(), "send", "m1", "lan@example.com", "Re: Alpha", "Yes"),
				Fingerprint.of(USER, RUN, "other", "m1", "lan@example.com", "Re: Alpha", "Yes"),
				Fingerprint.of(USER, RUN, "send", "m2", "lan@example.com", "Re: Alpha", "Yes"),
				Fingerprint.of(USER, RUN, "send", null, "lan@example.com", "Re: Alpha", "Yes"),
				Fingerprint.of(USER, RUN, "send", "m1", "ben@example.com", "Re: Alpha", "Yes"),
				Fingerprint.of(USER, RUN, "send", "m1", "lan@example.com", "Re: Beta", "Yes"),
				Fingerprint.of(USER, RUN, "send", "m1", "lan@example.com", "Re: Alpha", "yes")));

		assertThat(values).hasSize(9);
	}

	@Test
	void aCharacterCannotMoveToTheNextPart() {
		assertThat(Fingerprint.of(USER, RUN, "send", "m1", "lan@example.com", "Re: AlphaY", "es")).isNotEqualTo(BASE);
	}

}
