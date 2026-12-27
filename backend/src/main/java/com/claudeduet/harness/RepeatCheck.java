package com.claudeduet.harness;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Notices an agent that goes in circles: the same read for the third time, or in the pattern A, B, A, while nothing that
 * was asked for in between brought something new.
 */
final class RepeatCheck {

	private static final class Asked {

		private final String key;

		private boolean foundSomethingNew;

		private Asked(String key) {
			this.key = key;
		}

	}

	private final List<Asked> asked = new ArrayList<>();

	/** The order of the arguments does not matter. */
	private static String key(String tool, Map<String, Object> arguments) {
		return tool + new TreeMap<>(arguments);
	}

	boolean isRepetition(String tool, Map<String, Object> arguments) {
		String key = key(tool, arguments);
		List<Integer> before = new ArrayList<>();
		for (int i = 0; i < asked.size(); i++) {
			if (asked.get(i).key.equals(key)) {
				before.add(i);
			}
		}
		if (before.isEmpty()) {
			return false;
		}
		List<Asked> since = asked.subList(before.getLast() + 1, asked.size());
		return (before.size() >= 2 || !since.isEmpty()) && since.stream().noneMatch(read -> read.foundSomethingNew);
	}

	/** Remembers a read and returns what to run when it brought something new. */
	Runnable asked(String tool, Map<String, Object> arguments) {
		Asked read = new Asked(key(tool, arguments));
		asked.add(read);
		return () -> read.foundSomethingNew = true;
	}

}
