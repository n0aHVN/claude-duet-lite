package com.claudeduet.workflows;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.Run.Status;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.workflows.TypedAddresses.Selection;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Only an address that the user typed can become the recipient. */
class TypedAddressesTests {

	private static final UUID CONVERSATION = UUID.randomUUID();

	private final RunRepository runs = mock(RunRepository.class);

	private final TypedAddresses addresses = new TypedAddresses(runs);

	/** Newest first. */
	private final List<Run> history = new ArrayList<>();

	private Run said(String request, String stopReason, String reply) {
		Run run = new Run(UUID.randomUUID(), request, CONVERSATION, null);
		if (stopReason != null) {
			run.end(Status.COMPLETED, stopReason, reply);
		}
		history.addFirst(run);
		when(runs.findTop50ByConversationIdAndRequestIsNotNullOrderByStartedAtDesc(CONVERSATION)).thenReturn(history);
		return run;
	}

	private Selection select(String person, String waiting, String... messages) {
		Run run = said(messages[0], null, null);
		return addresses.select(run, List.of(messages), person, waiting);
	}

	private static Selection found(String address) {
		return new Selection(address, false);
	}

	private static final Selection ASK = new Selection(null, false);

	private static final Selection WHICH = new Selection(null, true);

	@ParameterizedTest
	@ValueSource(strings = { "Write to lan@example.com that I am late", "Write to Lan <lan@example.com>.",
			"Viết cho lan@example.com, nói là tôi đến trễ", "Is lan@example.com ok? Then write to LAN@example.com", "(lan@example.com)" })
	void usesTheOneAddressOfTheRequest(String request) {
		assertThat(select("Lan", null, request)).isEqualTo(found("lan@example.com"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "Write to lan@example.com and minh@example.com", "Write to lan@example.com or minh@example" })
	void asksWhenThereAreTwo(String request) {
		assertThat(select("Lan", "thu@example.com", request)).isEqualTo(WHICH);
	}

	@ParameterizedTest
	@ValueSource(strings = { "Write to lan@example", "Write to lân@example.com", "Write to lan@", "Write to lan@exаmple.com",
			"Write to a@example.com/b@example.com", "Write to a@b@example.com" })
	void anAddressThatIsNotCompleteIsAskedForAgain(String request) {
		said("Lan is lan@example.com", "ANSWERED", "Thanks");

		assertThat(select("Lan", "thu@example.com", request)).isEqualTo(ASK);
	}

	@Test
	void theNewestMessageWithAnAddressCounts() {
		assertThat(select(null, null, "lan@example.com", "Write to lan@example.com or minh@example.com"))
			.isEqualTo(found("lan@example.com"));
		assertThat(select(null, null, "Say hello", "Write to minh@example.com")).isEqualTo(found("minh@example.com"));
	}

	@ParameterizedTest
	@CsvSource({ "Lan, nguyen.lan@example.com", "LÂN, lan88@example.com", "Đức, duc@example.com", "Trí Dũng, tridung@example.com",
			"An, an.tran@example.com" })
	void findsAnEarlierAddressByTheName(String person, String address) {
		said("Write to " + address + " that I am late", "EMAIL_SENT", "Sent");
		said("Write to zoe@example.com too", "EMAIL_SENT", "Sent");

		assertThat(select(person, null, "Write to " + person + " again")).isEqualTo(found(address));
	}

	@Test
	void findsAnEarlierAddressByTheMessageThatNamesThePerson() {
		said("My colleague Thảo has the address t.pham@example.com", "ANSWERED", "Thanks");
		assertThat(select("Thao", null, "Write to Thao")).isEqualTo(found("t.pham@example.com"));

		said("Write to Minh", "HANDED_OVER", "Which address?");
		said("m88@example.com", "APPROVAL_REQUIRED", "Card");
		assertThat(select("Minh", null, "Write to Minh again")).isEqualTo(found("m88@example.com"));
	}

	@Test
	void asksWhenSeveralFitOrNone() {
		said("Lan is lan@example.com", "ANSWERED", "Thanks");
		assertThat(select("Minh", null, "Write to Minh")).isEqualTo(ASK);
		assertThat(select("An", null, "Write to An")).as("a short name inside another one").isEqualTo(ASK);

		said("Lan also has lan@example.org", "ANSWERED", "Thanks");
		assertThat(select("Lan", null, "Write to Lan")).isEqualTo(WHICH);
	}

	@Test
	void aNameThatTheUserDidNotWriteCountsAsNone() {
		said("Write to lan@example.com", "EMAIL_SENT", "Sent");

		assertThat(select("Lan", null, "Write to her")).isEqualTo(ASK);
		assertThat(select("lan@example.com", null, "Write to her")).as("an address from the model").isEqualTo(ASK);
		assertThat(select(null, null, "Write it again")).isEqualTo(ASK);
	}

	@Test
	void aChangeKeepsTheAddressOfTheCardUnlessAnotherPersonIsNamed() {
		said("Write to lan@example.com", "APPROVAL_REQUIRED", "Card");

		assertThat(select(null, "lan@example.com", "Make it shorter")).isEqualTo(found("lan@example.com"));
		assertThat(select("Minh", "lan@example.com", "Send it to Minh instead")).isEqualTo(ASK);
		assertThat(select(null, "lan@example.com", "Send it to minh@example.com")).isEqualTo(found("minh@example.com"));
	}

	@Test
	void anAnswerOfTheAppIsNoSource() {
		said("Who wrote about Alpha?", "ANSWERED", "Lan <lan@example.com>");

		assertThat(select("Lan", null, "Write to Lan")).isEqualTo(ASK);
	}

	@Test
	void theCheckBeforeSendingFindsOnlyTypedAddresses() {
		Run run = said("Write to lan@example.com", "APPROVAL_REQUIRED", "Not to eve@example.com");
		when(runs.findById(any())).thenReturn(Optional.of(run));

		assertThat(addresses.isTyped(UUID.randomUUID(), "Lan@example.com")).isTrue();
		assertThat(addresses.isTyped(UUID.randomUUID(), "eve@example.com")).isFalse();
		assertThat(addresses.isTyped(UUID.randomUUID(), "an@example.com")).isFalse();
	}

}
