package com.claudeduet.watch;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

import com.claudeduet.persistence.Conversation;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.EmailWatchStateRepository;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidencePassage;
import com.claudeduet.persistence.EvidencePassageRepository;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.FoundEmailRepository;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RouteDecisionRepository;
import com.claudeduet.persistence.RoutePattern;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.routing.WorkflowRegistry;
import com.claudeduet.watch.WatchText.Problem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The runs of the email watch, and the messages that they become. A message, its sources and the state of its emails are
 * saved together, so that every email is reported once.
 */
@Component
public class AppMessages {

	public static final String URGENT_EMAIL = "URGENT_EMAIL";

	public static final String HOURLY_UPDATE = "HOURLY_UPDATE";

	public static final String WATCH_NOTICE = "WATCH_NOTICE";

	static final String NOTHING_URGENT = "NOTHING_URGENT";

	/** What a run does, as the first part of its key. */
	enum Kind {

		CHECK("email-check"), NOTICE("email-notice"), UPDATE("email-digest");

		private final String key;

		Kind(String key) {
			this.key = key;
		}

	}

	/** {@code emails} are the entries that it reports. {@code problem} is the failure that it is about, or null. */
	record Message(Status status, String stopReason, String text, List<Evidence> evidence, List<EvidencePassage> passages,
			Collection<UUID> emails, Problem problem) {

		/** Without the text, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Message[" + stopReason + "]";
		}

	}

	private static final Logger log = LoggerFactory.getLogger(AppMessages.class);

	private final ReentrantLock work = new ReentrantLock();

	private final RunRepository runs;

	private final RouteDecisionRepository routes;

	private final EvidenceRepository evidence;

	private final EvidencePassageRepository passages;

	private final ConversationRepository conversations;

	private final FoundEmailRepository found;

	private final EmailWatchStateRepository states;

	private final TransactionTemplate transaction;

	AppMessages(RunRepository runs, RouteDecisionRepository routes, EvidenceRepository evidence, EvidencePassageRepository passages,
			ConversationRepository conversations, FoundEmailRepository found, EmailWatchStateRepository states,
			TransactionTemplate transaction) {
		this.runs = runs;
		this.routes = routes;
		this.evidence = evidence;
		this.passages = passages;
		this.conversations = conversations;
		this.found = found;
		this.states = states;
		this.transaction = transaction;
	}

	/** A check and an hourly message never work at the same time. */
	<T> T alone(Supplier<T> job) {
		work.lock();
		try {
			return job.get();
		}
		finally {
			work.unlock();
		}
	}

	/** In the language that the user typed last. */
	WatchText text(UUID userId) {
		return WatchText.of(runs.findFirstByUserIdAndRequestIsNotNullOrderByStartedAtDesc(userId).map(Run::getRequest).orElse(null));
	}

	/** Starts a run. Its key is the time, with a number when there is one with this time already. */
	Run start(UUID userId, Kind kind, Instant now) {
		String key = kind.key + ":" + now.truncatedTo(ChronoUnit.SECONDS);
		String free = key;
		for (int i = 2; runs.existsByUserIdAndScheduleKey(userId, free); i++) {
			free = key + "#" + i;
		}
		return runs.save(Run.ofWatch(userId, free));
	}

	/** Starts the run for this due time, or gives nothing when there was one before. */
	Optional<Run> startOnce(UUID userId, Kind kind, String due) {
		String key = kind.key + ":" + due;
		try {
			return runs.existsByUserIdAndScheduleKey(userId, key) ? Optional.empty()
					: Optional.of(runs.save(Run.ofWatch(userId, key)));
		}
		catch (DataIntegrityViolationException ex) {
			return Optional.empty();
		}
	}

	/** Ends what a stop of the app has left open. */
	void endInterrupted(UUID userId) {
		runs.endOpenWatchOf(userId, Run.INTERRUPTED, Instant.now());
	}

	/** Deletes a run that found nothing. Many empty records a day would hide the useful ones. */
	void discard(Run run, int searches) {
		runs.deleteById(run.getId());
		log.info("Email check: nothing new after {} searches", searches);
	}

	/** Ends a run without a message. Does nothing when it has ended already, for example because the user disconnected. */
	void end(Run run, Status status, String stopReason) {
		transaction.executeWithoutResult(state -> runs.lockOpen(run.getId()).ifPresent(open -> {
			open.end(status, stopReason, null);
			routes.save(route(open));
		}));
	}

	/**
	 * Ends a run with a message in the latest conversation, and marks its emails as reported.
	 * @return false when nothing was saved: the user disconnected, or no email is open any more
	 */
	boolean say(Run run, Message message) {
		return Boolean.TRUE.equals(transaction.execute(state -> {
			UUID userId = run.getUserId();
			// Also makes a disconnect wait until the message is saved
			if (states.lock(userId).isEmpty()) {
				return false;
			}
			if (!message.emails().isEmpty() && found.done(message.emails(), run.getId(), Instant.now()) == 0) {
				return false;
			}
			if (message.problem() != null) {
				states.setLastErrorCode(userId, message.problem().name());
			}
			Run open = runs.lockOpen(run.getId()).orElse(null);
			if (open == null) {
				state.setRollbackOnly();
				return false;
			}
			UUID conversation = conversations.findFirstByUserIdOrderByLastMessageAtDesc(userId)
				.orElseGet(() -> conversations.save(new Conversation(userId)))
				.getId();
			open.intoConversation(conversation);
			// PostgreSQL cannot store the character NUL
			open.end(message.status(), message.stopReason(), message.text().replace("\0", ""));
			evidence.saveAll(message.evidence());
			passages.saveAll(message.passages());
			routes.save(route(open));
			return true;
		}));
	}

	/** No model recommended this path. */
	private static RouteDecision route(Run run) {
		boolean update = run.getScheduleKey().startsWith(Kind.UPDATE.key);
		return new RouteDecision(run.getId(), null, RoutePattern.WORKFLOW,
				update ? WorkflowRegistry.EMAIL_DIGEST : WorkflowRegistry.EMAIL_CHECK, null,
				update ? "Started by the timer" : "Started by a signal of Gmail");
	}

}
