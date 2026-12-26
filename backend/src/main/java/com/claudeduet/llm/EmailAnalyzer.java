package com.claudeduet.llm;

import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;

import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.OutputValidator.Result;
import org.springframework.stereotype.Component;

/** Turns one email into a checked record. */
@Component
public class EmailAnalyzer {

	/** The weekday helps with words such as "next Monday". */
	private static final DateTimeFormatter RECEIVED_AT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm (EEEE)",
			Locale.ENGLISH);

	private final PromptTemplate template = PromptTemplate.load("email-analysis", "v1");

	private final OutputValidator<EmailAnalysis> validator = new OutputValidator<>(template.schema(),
			EmailAnalysis.class);

	private final CheckedCall<EmailAnalysis> call;

	public EmailAnalyzer(ModelClient model) {
		this.call = new CheckedCall<>(model, template, validator);
	}

	/** For calls that belong to no run. */
	public Outcome<EmailAnalysis> analyze(Email email, ModelCallListener listener) {
		return analyze(email, listener, RunBudgets.defaults());
	}

	public Outcome<EmailAnalysis> analyze(Email email, ModelCallListener listener, RunBudget budget) {
		Map<String, String> values = Map.of("received_at", RECEIVED_AT.format(email.receivedAt()), "time_zone",
				email.receivedAt().getZone().getId(), "from", email.from(), "subject", email.subject(), "body",
				email.body());
		return call.run(values, analysis -> EmailRules.check(analysis, email), listener, budget);
	}

	/** Checks an answer again without calling the model. */
	public Result<EmailAnalysis> check(String output, Email email) {
		return validator.validate(output, analysis -> EmailRules.check(analysis, email));
	}

	public PromptTemplate template() {
		return template;
	}

}
