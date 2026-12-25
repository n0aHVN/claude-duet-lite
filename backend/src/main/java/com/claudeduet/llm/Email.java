package com.claudeduet.llm;

import java.time.ZonedDateTime;

/** The parts of an email that the model may see. {@code receivedAt} is in the user's time zone. */
public record Email(String from, String subject, String body, ZonedDateTime receivedAt) {
}
