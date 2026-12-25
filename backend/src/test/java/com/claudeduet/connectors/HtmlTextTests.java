package com.claudeduet.connectors;

import java.time.Duration;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class HtmlTextTests {

	@ParameterizedTest
	@CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
			<p>Hi <b>Minh</b></p>                                    | Hi Minh
			<STYLE type=x>p{color:red}</STYLE ><p>Hi</p>             | Hi
			<title>T</title><script>if (a<b) x()</script>Hi          | Hi
			<!-- <p>hidden</p> -->Hi                                 | Hi
			5 &lt; 6 &amp; T&#39;s                                   | 5 < 6 & T's
			Budget < 5000, a <b                                      | Budget < 5000, a
			1 < 2 and 3 > 2                                          | 1 < 2 and 3 > 2
			Hi<br>there                                              | Hi there
			""")
	void readsHtmlAsText(String html, String expected) {
		assertThat(HtmlText.read(html).replaceAll("\\s+", " ").strip()).isEqualTo(expected);
	}

	@ParameterizedTest
	@ValueSource(strings = { "<style>", "<", "<!--", "<script>x</scrip" })
	void isFastForTextMadeToBeSlow(String part) {
		assertTimeoutPreemptively(Duration.ofSeconds(5),
				() -> HtmlText.read(part.repeat(200_000)));
	}

}
