package com.claudeduet.evaluation;

import java.io.IOException;

/** One run of an evaluation: first the model is asked, then the saved answers are graded. */
interface EvaluationRun {

	/** Calls the model for everything, or only for what is not measured. Saves after each call. */
	void measure(boolean onlyMissing) throws IOException, InterruptedException;

	/** Makes the report from the saved answers, without a model. */
	String report() throws IOException;

}
