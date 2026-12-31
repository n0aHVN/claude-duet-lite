package com.claudeduet.watch;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.claudeduet.common.Backoff;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.gmail.GmailSignals;
import com.claudeduet.persistence.OAuthCredential;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.watch.EmailWatch.Result;
import com.claudeduet.watch.WatchText.Problem;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Waits for the signals of Gmail in a thread of its own, and starts a check for them. Several signals that wait together
 * lead to one check. After a time without listening it starts with a catch-up. Exists only when the watch is switched on.
 */
@Component
@ConditionalOnProperty("app.watch.enabled")
public class SignalListener {

	/** After such a time without listening, a check is a catch-up. */
	private static final Duration LISTENED = Duration.ofMinutes(15);

	private static final Duration REGISTER_AGAIN = Duration.ofDays(1);

	private static final Duration FAILS_LONG = Duration.ofMinutes(5);

	private static final Duration MINUTE = Duration.ofMinutes(1);

	private static final Duration NOT_CONNECTED = Duration.ofSeconds(5);

	/** Against an endless loop when a check never gets to an end. */
	private static final int MAX_CHECKS = 50;

	private static final Logger log = LoggerFactory.getLogger(SignalListener.class);

	private final GmailSignals signals;

	private final EmailWatch watch;

	private final GoogleConnectionService connections;

	private final Clock clock;

	private final Backoff backoff = new Backoff(Duration.ofSeconds(5));

	/** Null before the first time. Also set when the signals did not answer: that is still listening. */
	private volatile Instant lastAsked;

	/** A catch-up that could not be finished. */
	private volatile boolean catchUpOpen;

	private Instant registeredAt;

	/** The sign-in that the registration belongs to. */
	private Instant registeredFor;

	/** Null when the last check was finished. */
	private Instant checkAgainAt;

	/** Null while the signals answer. */
	private Instant failingSince;

	private int failures;

	private volatile Thread thread;

	@Autowired
	SignalListener(GmailSignals signals, EmailWatch watch, GoogleConnectionService connections) {
		this(signals, watch, connections, Clock.systemUTC());
	}

	SignalListener(GmailSignals signals, EmailWatch watch, GoogleConnectionService connections, Clock clock) {
		this.signals = signals;
		this.watch = watch;
		this.connections = connections;
		this.clock = clock;
	}

	@EventListener(ApplicationReadyEvent.class)
	void start() {
		thread = Thread.ofPlatform().daemon().name("email-watch").start(() -> {
			while (!Thread.currentThread().isInterrupted()) {
				try {
					Thread.sleep(turn());
				}
				catch (InterruptedException ex) {
					return;
				}
			}
		});
	}

	/** A check that is stopped here goes on after the next start, because everything that waits is saved. */
	@PreDestroy
	void stop() throws InterruptedException {
		if (thread != null) {
			thread.interrupt();
			thread.join(Duration.ofSeconds(5));
		}
	}

	/** Whether the app has not listened for a while, and has not yet looked for what it missed. */
	boolean isCatchUpDue() {
		Instant last = lastAsked;
		return catchUpOpen || last == null || last.isBefore(clock.instant().minus(LISTENED));
	}

	/**
	 * One round: does what is due, then waits for signals.
	 * @return how long to wait before the next round
	 */
	Duration turn() {
		OAuthCredential connection = null;
		try {
			connection = connections.current().orElse(null);
			if (connection == null) {
				registeredAt = null;
				return NOT_CONNECTED;
			}
			return listen(connection);
		}
		catch (ConnectorException ex) {
			return failed(connection.getUserId(), ex);
		}
		catch (RuntimeException ex) {
			// Such as a database that does not answer. Without the message, which could hold content.
			log.warn("The email watch failed: {}", ex.getClass().getSimpleName());
			return MINUTE;
		}
	}

	private Duration listen(OAuthCredential connection) {
		UUID userId = connection.getUserId();
		if (!mayRead(userId)) {
			report(userId, Problem.SIGN_IN);
			registeredAt = null;
			return NOT_CONNECTED;
		}
		if (!signals.isConfigured()) {
			report(userId, Problem.SETUP);
			return MINUTE;
		}
		if (isCatchUpDue()) {
			catchUpOpen = true;
			if (check(userId, true, false) == Result.RETRY) {
				return MINUTE;
			}
			catchUpOpen = false;
			checkAgainAt = null;
		}
		lastAsked = clock.instant();
		if (checkAgainAt != null && !clock.instant().isBefore(checkAgainAt)) {
			check(userId, false, false);
		}
		// Gmail sends a signal at once, so nothing is missed between the catch-up and here
		if (registeredAt == null || !connection.getUpdatedAt().equals(registeredFor)
				|| registeredAt.isBefore(clock.instant().minus(REGISTER_AGAIN))) {
			signals.register(userId);
			registeredAt = clock.instant();
			registeredFor = connection.getUpdatedAt();
		}
		boolean signal = signals.await();
		failingSince = null;
		failures = 0;
		watch.works(userId, Problem.SIGNALS, Problem.SETUP);
		// After a sleep of the computer the next round starts with a catch-up
		if (signal && !isCatchUpDue()) {
			check(userId, false, true);
		}
		return Duration.ZERO;
	}

	private Result check(UUID userId, boolean catchUp, boolean signal) {
		Result result = watch.check(userId, clock.instant(), catchUp, signal);
		for (int i = 1; result == Result.MORE && i < MAX_CHECKS; i++) {
			result = watch.check(userId, clock.instant(), false, false);
		}
		checkAgainAt = (result == Result.DONE) ? null : clock.instant().plus(MINUTE);
		return result;
	}

	private Duration failed(UUID userId, ConnectorException ex) {
		Instant now = clock.instant();
		if (failingSince == null) {
			failingSince = now;
		}
		if (!mayRead(userId)) {
			// The next round says so
			return Duration.ZERO;
		}
		if (ex.getCode() != Code.CONNECTOR_UNAVAILABLE) {
			report(userId, Problem.SETUP);
		}
		else if (!now.isBefore(failingSince.plus(FAILS_LONG))) {
			report(userId, Problem.SIGNALS);
		}
		Duration wait = backoff.delay(Math.min(failures++, 4));
		return (wait.compareTo(MINUTE) > 0) ? MINUTE : wait;
	}

	private void report(UUID userId, Problem problem) {
		Instant now = clock.instant();
		watch.start(userId, now);
		watch.report(userId, problem, now);
	}

	private boolean mayRead(UUID userId) {
		return connections.findUsable(userId, GoogleConnectionService.GMAIL_SCOPE).isPresent();
	}

}
