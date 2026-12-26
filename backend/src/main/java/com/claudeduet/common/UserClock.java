package com.claudeduet.common;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** The clock of the user. Its zone comes from the setting {@code app.time-zone}. */
public final class UserClock {

	private static final DateTimeFormatter NOW = DateTimeFormatter.ofPattern("EEEE yyyy-MM-dd'T'HH:mm:ssxxx '('VV')'",
			Locale.ENGLISH);

	private UserClock() {
	}

	/** An empty setting means the zone of this computer. */
	public static Clock of(String zone) {
		return Clock.system(zone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(zone));
	}

	/** For a prompt. With the weekday, because models often calculate it wrong. */
	public static String describe(Instant time, ZoneId zone) {
		return NOW.format(time.atZone(zone));
	}

}
