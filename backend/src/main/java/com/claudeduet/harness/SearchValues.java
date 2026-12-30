package com.claudeduet.harness;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.claudeduet.common.UserClock;
import com.claudeduet.connectors.ConnectorException;
import com.claudeduet.connectors.ConnectorException.Code;
import com.claudeduet.connectors.SourceType;
import com.claudeduet.connectors.calendar.CalendarRange;
import com.claudeduet.connectors.gmail.GmailQuery;
import com.claudeduet.connectors.gmail.GmailQuery.Mailbox;
import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.mcp.ToolDefinitions;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

/** Lets the model turn a request into the values of one search. Code checks them with the rules of the tool. */
public final class SearchValues {

	private static final String NONE = "none";

	private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
	record Values(String keywords, String sender, String mailbox, String from, String to, boolean unreadOnly,
			int maxResults) {
	}

	/** Arguments that the tool accepts, and the period in words. */
	public record Search(String tool, Map<String, Object> arguments, String period, int maxResults) {

		/** With at most so many results, only from the emails that the user received. */
		public Map<String, Object> received(int most) {
			Map<String, Object> changed = new LinkedHashMap<>(arguments);
			changed.put("mailbox", Mailbox.RECEIVED.id());
			changed.put("max_results", most);
			return changed;
		}

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Search[" + tool + "]";
		}

	}

	private final CheckedCall<Values> values;

	private final ToolDefinitions definitions;

	/** Its zone is the user's. */
	private final Clock clock;

	public SearchValues(ModelClient model, ToolDefinitions definitions, Clock clock) {
		PromptTemplate template = PromptTemplate.load("lookup-arguments", "v2");
		this.values = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Values.class));
		this.definitions = definitions;
		this.clock = clock;
	}

	/** The values of the prompt. {@code earlierMessages} is "none", or the conversation that the request belongs to. */
	public Map<String, String> context(SourceType source, String request, String earlierMessages, Instant now) {
		return Map.of("now", UserClock.describe(now, clock.getZone()), "source", source.name().toLowerCase(Locale.ROOT),
				"earlier_messages", earlierMessages, "request", request);
	}

	/** Null when the model twice gave nothing that can be searched for. */
	public Search propose(SourceType source, Map<String, String> context, Instant now, ModelCallListener listener,
			RunBudget budget) {
		Values proposed = values.run(context, answer -> check(source, answer, now), listener, budget).value();
		return (proposed != null) ? search(source, proposed, now) : null;
	}

	private static String tool(SourceType source) {
		return switch (source) {
			case GMAIL -> ToolDefinitions.GMAIL_SEARCH;
			case CALENDAR -> ToolDefinitions.CALENDAR_LIST;
		};
	}

	private List<String> check(SourceType source, Values proposed, Instant now) {
		try {
			search(source, proposed, now);
			return List.of();
		}
		catch (ConnectorException ex) {
			return List.of(ex.getMessage());
		}
	}

	/** Applies the rules of the tool before it is called, because it is called only once. */
	private Search search(SourceType source, Values proposed, Instant now) {
		Map<String, Object> arguments = new LinkedHashMap<>();
		Instant from = time(source, "from", proposed.from());
		Instant to = time(source, "to", proposed.to());
		if (source == SourceType.GMAIL) {
			GmailQuery query = GmailQuery.of(given(proposed.keywords()), given(proposed.sender()),
					Mailbox.of(proposed.mailbox()), from, to, proposed.unreadOnly(), now);
			put(arguments, "keywords", query.keywords());
			put(arguments, "sender", query.sender());
			arguments.put("mailbox", query.mailbox().id());
			put(arguments, "unread_only", query.unreadOnly() ? true : null);
			from = query.from();
			to = query.to();
		}
		else {
			CalendarRange range = CalendarRange.of(from, to, now);
			from = range.from();
			to = range.to();
		}
		put(arguments, "from", iso(from));
		put(arguments, "to", (to != null) ? iso(to) : null);
		arguments.put("max_results", proposed.maxResults());
		definitions.find(tool(source)).orElseThrow().check(arguments);
		return new Search(tool(source), arguments,
				"from " + minute(from) + " until " + ((to != null) ? minute(to) : "now"), proposed.maxResults());
	}

	private static void put(Map<String, Object> arguments, String name, Object value) {
		if (value != null) {
			arguments.put(name, value);
		}
	}

	private static String given(String value) {
		return (value.isBlank() || value.strip().equalsIgnoreCase(NONE)) ? null : value;
	}

	private static Instant time(SourceType source, String name, String value) {
		if (given(value) == null) {
			return null;
		}
		try {
			return OffsetDateTime.parse(value).toInstant();
		}
		catch (DateTimeException ex) {
			throw new ConnectorException(Code.INVALID_ARGUMENTS, source,
					name + " must be a time in ISO 8601 with an offset, or none");
		}
	}

	private String iso(Instant time) {
		return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(time.atZone(clock.getZone()).toOffsetDateTime());
	}

	private String minute(Instant time) {
		return MINUTE.format(time.atZone(clock.getZone()));
	}

}
