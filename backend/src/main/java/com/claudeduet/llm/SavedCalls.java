package com.claudeduet.llm;

import java.util.List;
import java.util.Optional;

import com.claudeduet.llm.ModelClient.Reply;

/** The answers that the model already gave in a run. A run that continues gets them again instead of asking anew. */
public interface SavedCalls {

	/** For calls whose run is never continued, such as the evaluation. */
	SavedCalls NONE = new SavedCalls() {

		@Override
		public Optional<Reply> next(PromptTemplate prompt) {
			return Optional.empty();
		}

		@Override
		public void save(PromptTemplate prompt, Reply reply) {
		}

		@Override
		public List<Reply> takeDiscarded() {
			return List.of();
		}

	};

	/**
	 * The saved answer to the next call with this prompt, or empty when the model has to be asked.
	 * @throws CannotContinueException when the prompt was changed since
	 */
	Optional<Reply> next(PromptTemplate prompt);

	/** Saves the answer to a call that {@link #next} did not have. */
	void save(PromptTemplate prompt, Reply reply);

	/** Answers that no longer fit, because a read found something else this time. They were paid, so they still count. */
	List<Reply> takeDiscarded();

	/** The steps of one worker of the run, counted on their own. */
	default SavedCalls scope(String name) {
		return this;
	}

	/** Nothing more is saved here, because nobody waits for the worker any more. */
	default void close() {
	}

}
