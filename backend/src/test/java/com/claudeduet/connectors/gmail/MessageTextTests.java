package com.claudeduet.connectors.gmail;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartBody;
import com.google.api.services.gmail.model.MessagePartHeader;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MessageTextTests {

	@Test
	void usesTheNamedCharacterSetWhenTheTextIsNotUtf8() {
		MessagePart part = new MessagePart().setMimeType("text/plain")
			.setHeaders(List.of(new MessagePartHeader().setName("Content-Type")
				.setValue("text/plain; charset=\"iso-8859-1\"")))
			.setBody(new MessagePartBody().encodeData("Café".getBytes(StandardCharsets.ISO_8859_1)));
		assertThat(MessageText.of(part)).isEqualTo("Café");

		part.getBody().encodeData("Họp lúc 10 giờ".getBytes(StandardCharsets.UTF_8));
		assertThat(MessageText.of(part)).isEqualTo("Họp lúc 10 giờ");
	}

	@Test
	void stopsAtDeeplyNestedParts() {
		MessagePart part = new MessagePart().setMimeType("text/plain")
			.setBody(new MessagePartBody().encodeData("deep".getBytes(StandardCharsets.UTF_8)));
		for (int i = 0; i < 100; i++) {
			part = new MessagePart().setMimeType("multipart/mixed").setParts(List.of(part));
		}
		assertThat(MessageText.of(part)).isEmpty();
	}

}
