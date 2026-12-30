package com.claudeduet.connectors.gmail;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;

import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.gmail.OutgoingMessage.Address;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class OutgoingMessageTests {

	private static final UUID APPROVAL = UUID.randomUUID();

	private static String message(String subject, String text, String answeredId, String references) {
		String raw = OutgoingMessage.raw("lan@example.com", subject, text, APPROVAL, answeredId, references);
		return new String(Base64.getUrlDecoder().decode(raw), StandardCharsets.US_ASCII);
	}

	private static String text(String message) {
		return new String(Base64.getMimeDecoder().decode(message.split("\r\n\r\n", 2)[1]), StandardCharsets.UTF_8);
	}

	@Test
	void hasTheHeadersOfAReplyAndOneRecipient() {
		String message = message("Re: Alpha", "I can join.\nLan", "<b@mail.example.com>", "<a@mail.example.com>");

		assertThat(message.split("\r\n\r\n", 2)[0]).isEqualTo("""
				To: lan@example.com
				Subject: Re: Alpha
				In-Reply-To: <b@mail.example.com>
				References: <a@mail.example.com>
				 <b@mail.example.com>
				X-Claude-Duet-Approval: %s
				MIME-Version: 1.0
				Content-Type: text/plain; charset=UTF-8
				Content-Transfer-Encoding: base64""".formatted(APPROVAL).replace("\n", "\r\n"));
		assertThat(text(message)).isEqualTo("I can join.\r\nLan");
	}

	@Test
	void keepsVietnameseTextAndSubject() {
		String subject = "Re: Họp Beta đổi phòng, xin xác nhận lại giúp mình trước chiều thứ Hai nhé";
		String message = message(subject, "Mình đồng ý.", "", "");

		assertThat(message.lines()).allSatisfy(line -> assertThat(line).hasSizeLessThanOrEqualTo(78 + 10));
		StringBuilder decoded = new StringBuilder();
		Pattern.compile("=\\?UTF-8\\?B\\?([^?]*)\\?=").matcher(message).results()
			.forEach(word -> decoded.append(new String(Base64.getDecoder().decode(word.group(1)), StandardCharsets.UTF_8)));
		assertThat(decoded).hasToString(subject);
		assertThat(text(message)).isEqualTo("Mình đồng ý.");
		assertThat(message).doesNotContain("In-Reply-To", "References");
	}

	@Test
	void aValueCannotAddAHeader() {
		assertThatExceptionOfType(ConnectorException.class)
			.isThrownBy(() -> message("Re: x\r\nBcc: ben@example.com", "Hi", "", ""));
		assertThatExceptionOfType(ConnectorException.class).isThrownBy(
				() -> OutgoingMessage.raw("lan@example.com\r\nBcc: ben@example.com", "Re: x", "Hi", APPROVAL, "", ""));
		assertThat(message("Re: x", "Hi", "<a@b>\r\nBcc: ben@example.com", "x\r\nCc: ben@example.com"))
			.doesNotContain("ben@example.com");
	}

	@ParameterizedTest
	@CsvSource(delimiter = '|', value = { "Lan <lan@example.com>|Lan|lan@example.com",
			"\"Tran, Lan\" <lan@example.com>|Tran, Lan|lan@example.com", "lan@example.com|''|lan@example.com",
			"<lan@example.com>|''|lan@example.com" })
	void readsOneAddress(String header, String name, String address) {
		assertThat(OutgoingMessage.address(header)).contains(new Address(name, address));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "Lan", "lan@example", "a@example.com, b@example.com", "A <a@example.com>, B <b@example.com>",
			"lận@example.com", "Lan <lan@exämple.com>", "Lan <lan@@example.com>" })
	void refusesNoneSeveralAndOtherAddresses(String header) {
		assertThat(OutgoingMessage.address(header)).isEmpty();
	}

}
