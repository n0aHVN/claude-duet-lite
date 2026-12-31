package com.claudeduet.watch;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import com.claudeduet.connectors.gmail.GmailSignals;
import com.claudeduet.security.GoogleConnectionService;
import com.claudeduet.support.FakeGoogle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/** When the watch registers, listens, checks and catches up. One turn is one round of its thread. */
@ExtendWith(OutputCaptureExtension.class)
class SignalListenerTests extends WatchTest {

	/** Runs with the real time, and jumps when a test wants it. */
	private static final class JumpingClock extends Clock {

		private Duration ahead = Duration.ZERO;

		@Override
		public Instant instant() {
			return Instant.now().plus(ahead);
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

	}

	@Autowired
	private GmailSignals signals;

	@Autowired
	private GoogleConnectionService connections;

	@Autowired
	private ApplicationContext context;

	private final JumpingClock clock = new JumpingClock();

	private SignalListener listener;

	@BeforeEach
	void listen() {
		listener = new SignalListener(signals, watch, connections, clock);
	}

	private long searches() {
		return google.reads.stream().filter(read -> read.getPath().endsWith("/messages")).count();
	}

	@Test
	void doesNotExistWhenTheWatchIsOff() {
		assertThat(context.getBeansOfType(SignalListener.class)).isEmpty();
	}

	@Test
	void startsWithACatchUpAndThenRegisters() {
		mail("m1", 30);
		model.answer(ranked(normal("E1")));
		assertThat(listener.isCatchUpDue()).isTrue();

		assertThat(listener.turn()).isEqualTo(Duration.ZERO);

		assertThat(listener.isCatchUpDue()).isFalse();
		assertThat(list()).as("only urgent email counts in a catch-up").containsExactly("m1 DONE");
		assertThat(google.registrations).singleElement().satisfies(sent -> {
			assertThat(sent.path("topicName").asString()).isEqualTo("projects/test/topics/signals");
			assertThat(sent.path("labelIds").toString()).isEqualTo("[\"INBOX\"]");
		});
		assertThat(google.acknowledged).as("the signal of registering").containsExactly(1);
	}

	@Test
	void severalSignalsAreOneCheckAndNoneIsNoCheck(CapturedOutput output) {
		listener.turn();
		google.reads.clear();

		listener.turn();
		assertThat(searches()).isZero();

		google.signals.set(5);
		urgentMail("m1", 0);
		model.answer(ranked(high("E1")));
		listener.turn();

		assertThat(searches()).isEqualTo(1);
		assertThat(google.acknowledged).containsExactly(1, 5);
		assertThat(messages()).hasSize(1);
		assertThat(output.getAll()).doesNotContain("secretsignal", "service-", "wombat");
	}

	@Test
	void aSignalDuringACheckLeadsToTheNextOne() {
		listener.turn();
		google.signals.set(1);
		google.duringRead = () -> google.signals.set(1);
		listener.turn();
		google.duringRead = () -> {
		};
		google.reads.clear();

		listener.turn();

		assertThat(searches()).isPositive();
	}

	@Test
	void registersOnceADayAndAfterANewSignIn() {
		listener.turn();
		listener.turn();
		assertThat(google.registrations).hasSize(1);

		// In steps, because a jump of a day would be a catch-up
		while (clock.ahead.compareTo(Duration.ofHours(25)) < 0) {
			clock.ahead = clock.ahead.plusMinutes(14);
			listener.turn();
		}
		assertThat(google.registrations).hasSize(2);

		browser.signIn(FakeGoogle.ANNA);
		listener.turn();
		assertThat(google.registrations).hasSize(3);
	}

	@Test
	void aSleepOfTheComputerNeedsACatchUpButAQuietInboxDoesNot() {
		listener.turn();
		for (int i = 0; i < 4; i++) {
			clock.ahead = clock.ahead.plusMinutes(10);
			assertThat(listener.isCatchUpDue()).isFalse();
			listener.turn();
		}
		clock.ahead = clock.ahead.plusMinutes(16);
		assertThat(listener.isCatchUpDue()).isTrue();
	}

	@Test
	void signalsThatDoNotAnswerAreReportedOnceAfterFiveMinutes() {
		listener.turn();
		google.signalStatus = 503;

		assertThat(listener.turn()).isBetween(Duration.ofSeconds(5), Duration.ofSeconds(8));
		assertThat(messages()).isEmpty();
		for (int i = 0; i < 3; i++) {
			clock.ahead = clock.ahead.plusMinutes(6);
			assertThat(listener.turn()).isLessThanOrEqualTo(Duration.ofMinutes(1));
		}
		assertThat(messages()).singleElement().asString().startsWith("WATCH_NOTICE Google's signals");
		assertThat(listener.isCatchUpDue()).as("asking counts as listening").isFalse();

		google.signalStatus = 200;
		listener.turn();
		google.signalStatus = 503;
		listener.turn();
		clock.ahead = clock.ahead.plusMinutes(6);
		listener.turn();
		assertThat(messages()).as("again after it has worked").hasSize(2);
	}

	@Test
	void aRefusedSetupIsReportedAtOnce() {
		google.signalStatus = 403;
		listener.turn();
		listener.turn();

		assertThat(messages()).singleElement().asString().contains("not set up correctly");
	}

	@Test
	void aRefusedTopicIsReportedAtOnceToo() {
		google.registerStatus = 403;
		listener.turn();

		assertThat(messages()).singleElement().asString().contains("not set up correctly");
		assertThat(google.pulls).hasValue(0);
	}

	@Test
	void missingSettingsAreReportedAndNothingIsWatched() {
		GmailSignals missing = new GmailSignals(null, "http://localhost/", "http://localhost/", "", "", "", Duration.ofSeconds(1));
		listener = new SignalListener(missing, watch, connections, clock);
		google.reads.clear();

		listener.turn();
		listener.turn();

		assertThat(messages()).singleElement().asString().contains("not set up correctly");
		assertThat(google.reads).isEmpty();
	}

	@Test
	void waitsQuietlyWithoutAConnectionAndTellsAboutALostOne() {
		jdbc.update("UPDATE oauth_credential SET status = 'REAUTH_REQUIRED'");
		listener.turn();
		listener.turn();
		assertThat(messages()).singleElement().asString().contains("connect Google again");

		connections.disconnect(anna);
		google.reads.clear();
		assertThat(listener.turn()).isPositive();
		assertThat(google.reads).isEmpty();
		assertThat(google.registrations).isEmpty();
	}

}
