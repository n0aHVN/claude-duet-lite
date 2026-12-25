package com.claudeduet.llm;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** What the model found in one email. Missing values are {@link #UNKNOWN}. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record EmailAnalysis(String evidenceQuote, String status, String reason, String priority, String summary,
		String action, Meeting meeting) {

	public static final String UNKNOWN = "unknown";

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	public record Meeting(boolean announced, String title, String date, String startTime, String endTime,
			String timeZone) {
	}

}
