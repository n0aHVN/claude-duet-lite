package com.claudeduet.workflows;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import com.claudeduet.approval.ApprovalService;
import com.claudeduet.approval.EventValues;
import com.claudeduet.conversation.ConversationContext;
import com.claudeduet.conversation.ConversationContext.LastReply;
import com.claudeduet.conversation.ConversationContext.Past;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.routing.RequestAnalysis;
import com.claudeduet.routing.RequestAnalyzer;
import com.claudeduet.workflows.OwnEventReader.Described;
import com.claudeduet.workflows.OwnEventReader.Typed;
import com.claudeduet.workflows.OwnEventReader.Waiting;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Made-up messages with the real model: twelve that describe an event (SC-012), and a few that complete or correct one.
 * Nothing is read, saved or created. Off by default, because it needs the key and costs a little.
 */
@Tag("live")
@SpringBootTest(properties = { "spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=none" })
class LiveOwnEventTests {

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	/** Tuesday. */
	private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-29T08:00:00+07:00");

	/** {@code expected} has one line for each event: label, title, date, start and end, with "-" for what is missing. */
	private record Case(List<String> earlier, List<Waiting> waiting, String request, String... expected) {
	}

	private static final Waiting LUNCH = waiting("W1", "Lunch", "2027-01-01T12:00", "2027-01-01T13:00");

	private static final Waiting GYM = waiting("W2", "Gym", "2027-01-02T08:00", "2027-01-02T09:00");

	private static final List<Case> DESCRIBED = List.of(one("Add lunch on Friday at 12:00 to my calendar", "- Lunch 2027-01-01 12:00 -"),
			one("Put dentist tomorrow at 3 pm in my calendar", "- Dentist 2026-12-30 15:00 -"),
			one("Add a call with Minh on 5 January 2027 from 9:00 to 9:45", "- Call with Minh 2027-01-05 09:00 09:45"),
			one("Schedule yoga on Saturday at 7 for two hours", "- Yoga 2027-01-02 07:00 09:00"),
			one("Thêm ăn trưa với Hoa thứ Sáu lúc 12h vào lịch", "- Ăn trưa với Hoa 2027-01-01 12:00 -"),
			one("Tạo lịch khám mắt ngày mai lúc 15h30", "- Khám mắt 2026-12-30 15:30 -"),
			one("Please add picnic with Thu next Sunday at 10:00 in Tao Dan Park", "- Picnic with Thu 2027-01-10 10:00 -"),
			one("add gym today at 18:30 to my calendar", "- Gym 2026-12-29 18:30 -"),
			one("New event: parent evening, 12/01/2027, 19:00-20:30", "- Parent evening 2027-01-12 19:00 20:30"),
			one("Block Thursday 14:00 to 16:00 for thesis writing", "- Thesis writing 2026-12-31 14:00 16:00"),
			one("Put car wash on Monday at 8:15 in my calendar", "- Car wash 2027-01-04 08:15 -"),
			one("Add lunch on Friday at 12:00 and gym on Saturday at 8:00 to my calendar", "- Lunch 2027-01-01 12:00 -",
					"- Gym 2027-01-02 08:00 -"));

	private static final List<Case> CONTINUED = List.of(one("Add lunch with Nam to my calendar", "- Lunch with Nam - - -"),
			new Case(List.of("Add lunch with Nam to my calendar"), List.of(), "Friday at 12", "- Lunch with Nam 2027-01-01 12:00 -"),
			new Case(List.of("Add lunch on Friday at 12:00 to my calendar"), List.of(LUNCH), "make it 13:00 instead", "W1 - - 13:00 -"),
			new Case(List.of("Add lunch on Friday at 12:00 and gym on Saturday at 8:00"), List.of(LUNCH, GYM), "make lunch 13:00 instead",
					"W1 - - 13:00 -"),
			new Case(List.of("Add lunch on Friday at 12:00 and gym on Saturday at 8:00"), List.of(LUNCH, GYM), "move the gym to Sunday",
					"W2 - 2027-01-03 - -"),
			new Case(List.of("Add lunch on Friday at 12:00 to my calendar"), List.of(LUNCH), "Also add dinner on Friday at 19:00",
					"- Dinner 2027-01-01 19:00 -"),
			new Case(List.of("Add lunch on Friday at 12:00 to my calendar"), List.of(LUNCH), "Yes, create it"));

	private static Case one(String request, String... expected) {
		return new Case(List.of(), List.of(), request, expected);
	}

	private static Waiting waiting(String label, String title, String start, String end) {
		return new Waiting(label, new EventValues(title, LocalDateTime.parse(start), LocalDateTime.parse(end), ZONE.getId(), "", "", true,
				List.of()));
	}

	@Autowired
	private ModelClient model;

	@Autowired
	private RequestAnalyzer analyzer;

	private long right(List<Case> cases) {
		OwnEventReader reader = new OwnEventReader(model);
		return cases.parallelStream().filter(one -> {
			List<String> found = reader.read(new Typed(one.earlier(), one.request()), one.waiting(), NOW.toInstant(), ZONE,
					ModelCallListener.NONE, RunBudgets.defaults()).map(events -> events.stream().map(LiveOwnEventTests::line).toList())
				.orElse(List.of("no answer"));
			boolean right = found.equals(List.of(one.expected()));
			System.out.println("Live own event: " + (right ? "right" : "WRONG") + " | " + one.request() + " | " + found);
			return right;
		}).count();
	}

	/** The title of a correction is left out when it only repeats the old one. */
	private static String line(Described event) {
		boolean correction = event.changes() != null;
		return String.join(" ", text(event.changes()), correction ? "-" : text(event.title()), text(event.date()), text(event.start()),
				text(event.end()));
	}

	private static String text(Object value) {
		return (value != null) ? value.toString() : "-";
	}

	@Test
	void readsWhatTheUserDescribes() {
		assertThat(right(DESCRIBED)).isGreaterThanOrEqualTo(9);
	}

	@Test
	void readsAnswersAndCorrections() {
		assertThat(right(CONTINUED)).isGreaterThanOrEqualTo(5);
	}

	/** The labelled cases cannot hold a waiting card. */
	@Test
	void describesACorrectionWhileTheCardWaits() {
		ConversationContext context = ConversationContext.of(List.of(new Past("Add lunch on Friday at 12:00 to my calendar",
				"I prepared an event from your message. Please check the card. Nothing is created before you press Approve and create.",
				List.of())), LastReply.ANSWER, ZONE);
		List<String> requests = List.of("make it 13:00 instead", "Also add dinner on Friday at 19:00", "Yes, create it", "đổi sang 13h nhé");
		long right = requests.parallelStream().filter(request -> {
			RequestAnalysis analysis = analyzer.analyze(request, context, Set.of(ApprovalService.Waiting.OWN_EVENTS), ModelCallListener.NONE,
					RunBudgets.defaults()).value();
			System.out.println("Live own event: routing | " + request + " | "
					+ ((analysis == null) ? "no answer" : analysis.intent() + " " + analysis.relation() + " " + analysis.confidence()));
			return analysis != null && analysis.intent() == RequestAnalysis.Intent.OWN_EVENT;
		}).count();
		assertThat(right).isGreaterThanOrEqualTo(3);
	}

}
