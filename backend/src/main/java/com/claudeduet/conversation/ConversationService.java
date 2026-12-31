package com.claudeduet.conversation;

import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.claudeduet.approval.EmailSender;
import com.claudeduet.approval.EventMaker;
import com.claudeduet.common.UserClock;
import com.claudeduet.conversation.ConversationContext.LastReply;
import com.claudeduet.conversation.ConversationContext.Past;
import com.claudeduet.persistence.Conversation;
import com.claudeduet.persistence.ConversationRepository;
import com.claudeduet.persistence.Evidence;
import com.claudeduet.persistence.EvidenceRepository;
import com.claudeduet.persistence.RouteDecision;
import com.claudeduet.persistence.RouteDecisionRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.routing.RunService;
import com.claudeduet.routing.RunService.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** Receives every message: finds its conversation, saves it, and only then lets {@link RunService} ask the model. */
@Service
public class ConversationService {

	private static final int MAX_EXCHANGES = 5;

	/** {@code messages} are sorted from oldest to newest. A run without a status has no reply yet. */
	public record Latest(UUID id, List<Result> messages) {
	}

	/** {@code previousRunId} is null when nothing came before. */
	record Loaded(ConversationContext context, UUID previousRunId) {
	}

	private final RunService runService;

	private final EmailSender sender;

	private final EventMaker maker;

	private final ConversationRepository conversations;

	private final RunRepository runs;

	private final EvidenceRepository evidence;

	private final RouteDecisionRepository routes;

	private final TransactionTemplate transaction;

	private final ZoneId zone;

	ConversationService(RunService runService, EmailSender sender, EventMaker maker, ConversationRepository conversations,
			RunRepository runs, EvidenceRepository evidence, RouteDecisionRepository routes, TransactionTemplate transaction,
			@Value("${app.time-zone}") String zone) {
		this.runService = runService;
		this.sender = sender;
		this.maker = maker;
		this.conversations = conversations;
		this.runs = runs;
		this.evidence = evidence;
		this.routes = routes;
		this.transaction = transaction;
		this.zone = UserClock.of(zone).getZone();
	}

	/**
	 * {@code conversationId} is null for the first message of a new conversation. Returns after the run has ended.
	 * @throws InvalidConversationException before anything is saved
	 */
	public Result send(UUID userId, String request, UUID conversationId) {
		Conversation conversation = (conversationId == null) ? new Conversation(userId)
				: conversations.findByIdAndUserId(conversationId, userId).orElseThrow(InvalidConversationException::new);
		if (conversationId != null) {
			// So that the model knows what became of a card
			sender.settle(conversationId);
			maker.settle(conversationId);
		}
		Loaded loaded = load(conversationId, Instant.MAX);
		// Ends before the model is called, so that no connection to the database waits for the model.
		Run run = transaction.execute(state -> {
			conversation.messageReceived();
			UUID id = conversations.save(conversation).getId();
			return runs.save(new Run(userId, request, id, loaded.previousRunId()));
		});
		return runService.start(run, loaded.context());
	}

	/**
	 * The caller has checked that the conversation belongs to the user. Null means a new conversation. Only messages from
	 * before {@code limit} count, so that a message that continues later knows the same as at first.
	 */
	Loaded load(UUID conversationId, Instant limit) {
		List<Run> newestFirst = (conversationId == null) ? List.of()
				: runs.findTop50ByConversationIdAndRequestIsNotNullAndStatusIsNotNullOrderByStartedAtDesc(conversationId)
					.stream()
					.filter(run -> run.getStartedAt().isBefore(limit))
					.toList();
		if (newestFirst.isEmpty()) {
			return new Loaded(ConversationContext.NEW, null);
		}
		Run openQuestion = openQuestion(newestFirst);
		List<Run> chosen = new ArrayList<>(newestFirst.subList(0, Math.min(MAX_EXCHANGES, newestFirst.size())));
		if (openQuestion != null && !chosen.contains(openQuestion)) {
			// Drops a middle one: the original request says what the task is.
			chosen.set(chosen.size() - 1, openQuestion);
		}
		Map<UUID, List<Evidence>> named = evidence
			.findByKeyRunIdInOrderByKeyPosition(chosen.stream().map(Run::getId).toList())
			.stream()
			.collect(Collectors.groupingBy(entry -> entry.getKey().runId()));
		List<Past> past = chosen.reversed()
			.stream()
			.map(run -> new Past(run.getRequest(), run.getReply(), named.getOrDefault(run.getId(), List.of())))
			.toList();
		LastReply last = (openQuestion != null) ? LastReply.QUESTION : LastReply.ANSWER;
		return new Loaded(ConversationContext.of(past, last, zone), newestFirst.getFirst().getId());
	}

	/**
	 * The message that the app is still asking about, or null. The app can ask several times in a row; the first message of
	 * such a chain is returned. A reply that asks to try again does not close the question.
	 */
	private static Run openQuestion(List<Run> newestFirst) {
		Run first = null;
		for (Run run : newestFirst) {
			if (RunService.QUESTIONS.contains(run.getStopReason())) {
				first = run;
			}
			else if (!RunService.TRY_AGAIN.contains(run.getStopReason())) {
				break;
			}
		}
		return first;
	}

	/** For the chat after the page was loaded. Empty when the user has never sent a message. */
	public Optional<Latest> latest(UUID userId) {
		return conversations.findFirstByUserIdOrderByLastMessageAtDesc(userId).map(conversation -> {
			sender.settle(conversation.getId());
			maker.settle(conversation.getId());
			List<Run> messages = runs.findTop100ByConversationIdOrderByStartedAtDesc(conversation.getId()).reversed();
			return new Latest(conversation.getId(), results(messages));
		});
	}

	/** Messages of the app that no page has shown yet, oldest first. */
	public List<Result> unread(UUID userId) {
		return results(runs.findTop50ByUserIdAndScheduleKeyIsNotNullAndConversationIdIsNotNullAndReadAtIsNullOrderByStartedAt(userId));
	}

	private List<Result> results(List<Run> messages) {
		List<UUID> ids = messages.stream().map(Run::getId).toList();
		Map<UUID, RouteDecision> decisions = routes.findAllById(ids)
			.stream()
			.collect(Collectors.toMap(RouteDecision::getRunId, Function.identity()));
		Map<UUID, List<Evidence>> sources = evidence.findByKeyRunIdInOrderByKeyPosition(ids)
			.stream()
			.collect(Collectors.groupingBy(source -> source.getKey().runId()));
		return messages.stream()
			.map(run -> new Result(run, decisions.get(run.getId()), sources.getOrDefault(run.getId(), List.of())))
			.toList();
	}

}
