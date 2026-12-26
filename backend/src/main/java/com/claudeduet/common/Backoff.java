package com.claudeduet.common;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.concurrent.ThreadLocalRandom;

/** How long to wait before the next try. It only calculates; the caller decides whether to try again. */
public record Backoff(Duration firstWait) {

	/** Doubles with each retry and adds up to half, so that several callers do not return at the same moment. */
	public Duration delay(int retries) {
		long delay = firstWait.toMillis() << retries;
		return Duration.ofMillis(delay + ThreadLocalRandom.current().nextLong(delay / 2 + 1));
	}

	/** Reads the header Retry-After: seconds or a date. Null when there is no usable value. */
	public static Duration retryAfter(String value) {
		if (value == null) {
			return null;
		}
		try {
			Duration wait = value.matches("\\d{1,6}") ? Duration.ofSeconds(Long.parseLong(value)) : Duration
				.between(Instant.now(), ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
			return wait.isNegative() ? Duration.ZERO : wait;
		}
		catch (DateTimeParseException ex) {
			return null;
		}
	}

}
