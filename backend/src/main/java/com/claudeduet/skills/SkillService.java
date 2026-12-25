package com.claudeduet.skills;

import java.util.UUID;

import com.claudeduet.llm.ModelCallListener;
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

}
