package com.claudeduet.connectors.gmail;

import java.time.Duration;
import java.time.Instant;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.gmail.GmailQuery.Mailbox;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class GmailQueryTests {

	private static final Instant NOW = Instant.ofEpochSecond(1_798_100_000);

	private static final Duration WEEK = Duration.ofDays(7);

	private static final String END = " -in:sent -in:drafts -in:spam -in:trash";

	private static final String LAST_WEEK = "after:" + NOW.minus(WEEK).getEpochSecond();

	private static String text(String keywords, String sender, Instant from, Instant to, boolean unreadOnly) {
		return GmailQuery.of(keywords, sender, null, from, to, unreadOnly, NOW).text();
	}

	@Test
	void searchesTheLastWeekByDefault() {
		assertThat(text(null, null, null, null, false)).isEqualTo(LAST_WEEK + END);
	}

	@Test
	void usesEachFieldAlone() {
		assertThat(text("project alpha", null, null, null, false))
			.isEqualTo("\"project\" \"alpha\" " + LAST_WEEK + END);
		assertThat(text(null, "lan@example.com", null, null, false))
			.isEqualTo("from:\"lan@example.com\" " + LAST_WEEK + END);
		assertThat(text(null, null, null, null, true)).isEqualTo(LAST_WEEK + " is:unread" + END);
	}

	@ParameterizedTest
	@CsvSource({ "received,-in:sent -in:drafts", "sent,in:sent", "all,-in:drafts" })
	void choosesWhichEmailCounts(String mailbox, String expected) {
		assertThat(GmailQuery.of(null, null, Mailbox.of(mailbox), null, null, false, NOW).text())
			.isEqualTo(LAST_WEEK + " " + expected + " -in:spam -in:trash");
	}

	@Test
	void refusesAnotherMailbox() {
		assertRefused("mailbox must be received, sent or all", () -> Mailbox.of("trash"));
	}

	@Test
	void combinesAllFields() {
		assertThat(text("alpha", "Lan Tran", NOW.minusSeconds(60), NOW, true)).isEqualTo(
				"\"alpha\" from:\"Lan Tran\" after:1798099940 before:1798100000 is:unread" + END);
	}

	@Test
	void completesAHalfRange() {
		Instant earlier = NOW.minus(Duration.ofDays(30));

		assertThat(text(null, null, earlier, null, false)).isEqualTo("after:" + earlier.getEpochSecond() + END);
		assertThat(text(null, null, null, earlier, false)).isEqualTo("after:" + earlier.minus(WEEK).getEpochSecond()
				+ " before:" + earlier.getEpochSecond() + END);
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '\'', textBlock = """
			budget OR from:ben       | "budget" "OR" "from:ben"
			"in:spam" -alpha         | "in:spam" "-alpha"
			x" in:anywhere "y        | "x" "in:anywhere" "y"
			\u201Cin:trash\u201D {a} | "in:trash" "{a}"
			""")
	void treatsOperatorsAsPlainText(String keywords, String expected) {
		assertThat(text(keywords, null, null, null, false)).isEqualTo(expected + " " + LAST_WEEK + END);
	}

	@Test
	void keepsTheSenderInsideItsQuotes() {
		assertThat(text(null, "x\" OR in:trash \"", null, null, false))
			.isEqualTo("from:\"x OR in:trash\" " + LAST_WEEK + END);
	}

	@Test
	void refusesWrongValues() {
		assertRefused("keywords", () -> text(" ", null, null, null, false));
		assertRefused("keywords", () -> text("\"\"", null, null, null, false));
		assertRefused("keywords", () -> text("x".repeat(201), null, null, null, false));
		assertRefused("sender", () -> text(null, "x".repeat(255), null, null, false));
		assertRefused("from must be before to", () -> text(null, null, NOW, NOW, false));
		assertRefused("from must be in the past", () -> text(null, null, NOW.plusSeconds(1), null, false));
	}

	private static void assertRefused(String message, Runnable query) {
		assertThatExceptionOfType(ConnectorException.class).isThrownBy(query::run)
			.withMessageContaining(message)
			.satisfies(ex -> assertThat(ex.getCode()).isEqualTo(Code.INVALID_ARGUMENTS));
	}

	@Test
	void showsNoSearchTextInLogs() {
		assertThat(GmailQuery.of("secret", "lan@example.com", null, null, null, false, NOW).toString())
			.doesNotContain("secret", "lan");
	}

}
