package com.claudeduet.orchestrator;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import com.claudeduet.orchestrator.ReviewScope.Answer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ReviewScopeTests {

	private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, ZoneId.of("Asia/Ho_Chi_Minh"));

	private static ReviewScope scope(Answer answer) {
		assertThat(ReviewScope.errors(answer, NOW.toLocalDate())).isEmpty();
		return ReviewScope.of(answer, NOW);
	}

	@Test
	void withoutDaysItIsOneWeekBackAndOneAhead() {
		ReviewScope scope = scope(new Answer("en", "Alpha", "none", "none", "none", "none"));

		assertThat(scope.emails()).isEqualTo(new ReviewScope.Period(NOW.minusDays(7), NOW));
		assertThat(scope.events()).isEqualTo(new ReviewScope.Period(NOW, NOW.plusDays(7)));
		assertThat(scope.periodNamed()).isFalse();
		assertThat(scope.emailBrief().input()).as("one search for a topic").hasSize(1);
		assertThat(scope.eventBrief().input()).as("one list for each date").hasSize(8);
	}

	@Test
	void namedDaysCountAsAWholeButEmailsEndNow() {
		ReviewScope scope = scope(new Answer("vi", "none", "2026-12-20", "2026-12-29", "2026-12-29", "2027-01-07"));

		assertThat(scope.topic()).isNull();
		assertThat(scope.emails().from()).isEqualTo("2026-12-20T00:00+07:00[Asia/Ho_Chi_Minh]");
		assertThat(scope.emails().to()).isEqualTo(NOW);
		assertThat(scope.events().from()).isEqualTo("2026-12-29T00:00+07:00[Asia/Ho_Chi_Minh]");
		assertThat(scope.events().to()).isEqualTo("2027-01-08T00:00+07:00[Asia/Ho_Chi_Minh]");
		assertThat(scope.events().lastDay()).isEqualTo("2027-01-07");
		assertThat(scope.periodNamed()).isTrue();
		assertThat(scope.emailBrief().input()).as("9 days back touch 10 dates").hasSize(10);
	}

	@Test
	void onlyOneSideCanHaveDays() {
		ReviewScope scope = scope(new Answer("en", "none", "none", "none", "2027-01-04", "2027-01-04"));

		assertThat(scope.emails().from()).isEqualTo(NOW.minusDays(7));
		assertThat(scope.events().firstDay()).isEqualTo(scope.events().lastDay()).isEqualTo("2027-01-04");
		assertThat(scope.periodNamed()).isTrue();
	}

	@ParameterizedTest
	@CsvSource(textBlock = """
			Alpha,             2026-12-20, none,       none,       none,       emails_from and emails_to
			Alpha,             yesterday,  2026-12-29, none,       none,       emails_from and emails_to
			Alpha,             2026-12-29, 2026-12-20, none,       none,       emails_to is before
			Alpha,             none,       none,       2026-01-01, 2027-01-31, longer than 366 days
			Alpha,             2027-01-02, 2027-01-05, none,       none,       in the future
			tell me all of it, none,       none,       none,       none,       topic must be
			' ',               none,       none,       none,       none,       topic must be""")
	void wrongValuesAreNamed(String topic, String emailsFrom, String emailsTo, String eventsFrom, String eventsTo, String error) {
		assertThat(ReviewScope.errors(new Answer("en", topic, emailsFrom, emailsTo, eventsFrom, eventsTo), NOW.toLocalDate()))
			.singleElement().asString().contains(error);
	}

}
