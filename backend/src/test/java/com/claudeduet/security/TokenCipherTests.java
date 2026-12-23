package com.claudeduet.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class TokenCipherTests {

	private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

	private final TokenCipher cipher = new TokenCipher(KEY);

	@Test
	void roundTripHidesTheToken() {
		byte[] encrypted = cipher.encrypt("refresh-secret");

		assertThat(new String(encrypted, StandardCharsets.ISO_8859_1)).doesNotContain("refresh-secret");
		assertThat(cipher.decrypt(encrypted)).isEqualTo("refresh-secret");
	}

	@Test
	void sameTokenEncryptsDifferentlyEachTime() {
		assertThat(cipher.encrypt("refresh-secret")).isNotEqualTo(cipher.encrypt("refresh-secret"));
	}

	@Test
	void alteredValueIsRejected() {
		byte[] encrypted = cipher.encrypt("refresh-secret");
		encrypted[encrypted.length - 1] ^= 1;

		assertThatException().isThrownBy(() -> cipher.decrypt(encrypted));
	}

	@Test
	void anotherKeyCannotDecrypt() {
		byte[] otherKey = new byte[32];
		otherKey[0] = 1;
		TokenCipher other = new TokenCipher(Base64.getEncoder().encodeToString(otherKey));

		assertThatException().isThrownBy(() -> other.decrypt(cipher.encrypt("refresh-secret")));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "not base64!", "c2hvcnQ=" })
	void badKeyStopsStartupWithoutRevealingIt(String key) {
		assertThatIllegalStateException().isThrownBy(() -> new TokenCipher(key))
			.withMessageContaining("TOKEN_ENCRYPTION_KEY must be 32 random bytes")
			.withNoCause();
	}

}
