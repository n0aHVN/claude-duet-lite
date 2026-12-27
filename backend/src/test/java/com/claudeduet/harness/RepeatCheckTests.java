package com.claudeduet.harness;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RepeatCheckTests {

	private static final String SEARCH = "gmail_search_messages";

	private static final Map<String, Object> LAN = Map.of("sender", "Lan");

	private static final Map<String, Object> HOA = Map.of("sender", "Hoa");

	private final RepeatCheck repeats = new RepeatCheck();

	private void read(Map<String, Object> arguments, boolean somethingNew) {
		Runnable found = repeats.asked(SEARCH, arguments);
		if (somethingNew) {
			found.run();
		}
	}

	@Test
	void theThirdTimeIsARepetition() {
		read(LAN, true);
		assertThat(repeats.isRepetition(SEARCH, LAN)).isFalse();

		read(LAN, false);
		assertThat(repeats.isRepetition(SEARCH, LAN)).isTrue();
	}

	@Test
	void goingBackIsARepetitionWhenTheReadInBetweenFoundNothingNew() {
		read(LAN, true);
		read(HOA, false);

		assertThat(repeats.isRepetition(SEARCH, LAN)).isTrue();
	}

	@Test
	void goingBackIsFineAfterSomethingNew() {
		read(LAN, true);
		read(HOA, true);

		assertThat(repeats.isRepetition(SEARCH, LAN)).isFalse();
	}

	@Test
	void otherArgumentsOrAnotherToolAreAnotherRead() {
		read(LAN, false);
		read(LAN, false);

		assertThat(repeats.isRepetition(SEARCH, HOA)).isFalse();
		assertThat(repeats.isRepetition("calendar_list_events", LAN)).isFalse();
	}

	@Test
	void theOrderOfTheArgumentsDoesNotMatter() {
		Map<String, Object> one = new LinkedHashMap<>();
		one.put("sender", "Lan");
		one.put("max_results", 5);
		Map<String, Object> other = new LinkedHashMap<>();
		other.put("max_results", 5);
		other.put("sender", "Lan");
		read(one, false);
		read(one, false);

		assertThat(repeats.isRepetition(SEARCH, other)).isTrue();
	}

}
