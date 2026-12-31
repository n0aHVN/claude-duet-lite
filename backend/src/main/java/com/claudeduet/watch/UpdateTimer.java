package com.claudeduet.watch;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import com.claudeduet.common.UserClock;
import com.claudeduet.security.GoogleConnectionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Starts the hourly message. Exists only when the watch is switched on. */
@Component
@ConditionalOnProperty("app.watch.enabled")
class UpdateTimer {

	private final HourlyUpdate update;

	private final SignalListener listener;

	private final GoogleConnectionService connections;

	private final Clock clock;

	UpdateTimer(HourlyUpdate update, SignalListener listener, GoogleConnectionService connections,
			@Value("${app.time-zone}") String zone) {
		this.update = update;
		this.listener = listener;
		this.connections = connections;
		this.clock = UserClock.of(zone);
	}

	@Scheduled(cron = "${app.watch.update-cron}", zone = "${app.time-zone}")
	void due() {
		String minute = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES).toString();
		connections.current()
			.map(connection -> connection.getUserId())
			.filter(userId -> connections.findUsable(userId, GoogleConnectionService.GMAIL_SCOPE).isPresent())
			.ifPresent(userId -> update.update(userId, minute, clock.instant(), listener::isCatchUpDue));
	}

}
