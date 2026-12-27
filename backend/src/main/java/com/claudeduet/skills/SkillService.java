package com.claudeduet.skills;

import java.util.Optional;
import java.util.UUID;

import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.persistence.SpanRepository;
import org.springframework.stereotype.Service;

/** Opens the Skills for one run. */
@Service
public class SkillService {

	private final SkillLibrary library;

	private final SkillSelector selector;

	private final SpanRepository spans;

	public SkillService(SkillLibrary library, SkillSelector selector, SpanRepository spans) {
		this.library = library;
		this.selector = selector;
		this.spans = spans;
	}

	/** Records which Skills were found. {@code listener} hears about model calls that choose a Skill. */
	public SkillSession start(UUID runId, ModelCallListener listener) {
		return new SkillSession(runId, library, selector, spans, listener);
	}

	/**
	 * The whole text of the Skill that fits the request. Empty when none fits, and also when the choice failed: a question
	 * can be answered without a Skill. The records of the run show which case it was.
	 */
	public Optional<String> procedureFor(UUID runId, String request, ModelCallListener listener, RunBudget budget) {
		SkillSession session = start(runId, listener);
		try {
			if (session.selectForRequest(request, budget).isEmpty()) {
				return Optional.empty();
			}
		}
		catch (ModelException | InvalidSkillChoiceException ex) {
			return Optional.empty();
		}
		StringBuilder procedure = new StringBuilder(session.load().content());
		session.linkedFiles().forEach(file -> procedure.append("\n\n").append(session.read(file).orElseThrow().content()));
		return Optional.of(procedure.toString());
	}

}
