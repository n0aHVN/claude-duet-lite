package com.claudeduet.security;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor;
import org.springframework.security.crypto.encrypt.AesBytesEncryptor.CipherAlgorithm;
import org.springframework.security.crypto.encrypt.BytesEncryptor;
import org.springframework.security.crypto.keygen.KeyGenerators;
import org.springframework.stereotype.Component;

/** Encrypts the Google refresh token with AES-256-GCM. A missing or wrong key stops startup. */
@Component
public class TokenCipher {

	private static final int KEY_BYTES = 32;

	private final BytesEncryptor encryptor;

	public TokenCipher(@Value("${app.token-encryption-key}") String base64Key) {
		this.encryptor = new AesBytesEncryptor(new SecretKeySpec(decodeKey(base64Key), "AES"),
				KeyGenerators.secureRandom(16), CipherAlgorithm.GCM);
	}

	private static byte[] decodeKey(String base64Key) {
		byte[] key;
		try {
			key = Base64.getDecoder().decode(base64Key.strip());
		}
		catch (IllegalArgumentException ex) {
			key = new byte[0]; // the cause could quote part of the key, so it is dropped
		}
		if (key.length != KEY_BYTES) {
			throw new IllegalStateException(
					"TOKEN_ENCRYPTION_KEY must be 32 random bytes in Base64. See docs/09-runbook.md.");
		}
		return key;
	}

	public byte[] encrypt(String token) {
		return encryptor.encrypt(token.getBytes(StandardCharsets.UTF_8));
	}

	/** Fails if the key has changed or the stored value was altered. */
	public String decrypt(byte[] encrypted) {
		return new String(encryptor.decrypt(encrypted), StandardCharsets.UTF_8);
	}

}
