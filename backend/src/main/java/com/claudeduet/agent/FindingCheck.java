package com.claudeduet.agent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.grounding.Passages.Passage;
import com.claudeduet.grounding.ReadItems;

/**
 * Decides which findings of a worker may be used: every source was read by this worker, and for each opened email some
 * quoted words are really in its text. It does not know whether the words mean what the statement says.
 */
public final class FindingCheck {

	public enum Refusal {

		UNKNOWN_SOURCE, QUOTE_NOT_FOUND

	}

	/** {@code refused} counts the dropped findings by reason. */
	public record Result(List<Checked> accepted, Map<Refusal, Integer> refused) {
	}

	private FindingCheck() {
	}

	/** {@code letter} begins the labels of the accepted findings. */
	public static Result check(List<Finding> findings, ReadItems items, String letter) {
		List<Checked> accepted = new ArrayList<>();
		Map<Refusal, Integer> refused = new EnumMap<>(Refusal.class);
		for (Finding finding : findings) {
			if (!items.labels().containsAll(finding.sources())) {
				refused.merge(Refusal.UNKNOWN_SOURCE, 1, Integer::sum);
				continue;
			}
			Map<String, Passage> places = places(finding, items);
			if (finding.sources().stream().anyMatch(source -> items.isOpened(source) && !places.containsKey(source))) {
				refused.merge(Refusal.QUOTE_NOT_FOUND, 1, Integer::sum);
				continue;
			}
			accepted.add(new Checked(letter + (accepted.size() + 1), finding, places));
		}
		return new Result(List.copyOf(accepted), refused);
	}

	/** The first quote of each source that is found. */
	private static Map<String, Passage> places(Finding finding, ReadItems items) {
		Map<String, Passage> places = new LinkedHashMap<>();
		for (Finding.Quote quote : finding.quotes()) {
			if (finding.sources().contains(quote.sourceLabel())) {
				Optional<Passage> place = items.find(quote.sourceLabel(), quote.quote());
				place.ifPresent(found -> places.putIfAbsent(quote.sourceLabel(), found));
			}
		}
		return places;
	}

}
