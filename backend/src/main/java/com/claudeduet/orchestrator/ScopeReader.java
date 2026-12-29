package com.claudeduet.orchestrator;

import java.time.ZonedDateTime;
import java.util.Map;
import java.util.Optional;

import com.claudeduet.common.UserClock;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.orchestrator.ReviewScope.Answer;
import org.springframework.stereotype.Component;

/** Lets the model read topic, days and language from a request. The tasks of the workers are written by code. */
@Component
class ScopeReader {

	private final CheckedCall<Answer> call;

	ScopeReader(ModelClient model) {
		PromptTemplate template = PromptTemplate.load("review-scope", "v1");
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Answer.class));
	}

	/**
	 * Empty when both answers of the model were invalid. {@code earlier} are the messages before the request, or "none".
	 * {@code now} is in the zone of the user.
	 */
	Optional<ReviewScope> read(String request, String earlier, ZonedDateTime now, ModelCallListener listener,
			RunBudget budget) {
		Map<String, String> values = Map.of("now", UserClock.describe(now.toInstant(), now.getZone()), "earlier_messages",
				earlier, "request", request);
		return Optional
			.ofNullable(call.run(values, answer -> ReviewScope.errors(answer, now.toLocalDate()), listener, budget).value())
			.map(answer -> ReviewScope.of(answer, now));
	}

}
