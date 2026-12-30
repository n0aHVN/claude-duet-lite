package com.claudeduet.workflows;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.workflows.MeetingReader.Asked;
import com.claudeduet.workflows.MeetingReader.Change;
import com.claudeduet.workflows.MeetingReader.Found;
import com.claudeduet.workflows.MeetingReader.Source;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fifteen made-up emails with the real model, five of them without a meeting (SC-009). Nothing is read, saved or created. Off
 * by default, because it needs the key and costs a little.
 */
@Tag("live")
@SpringBootTest(properties = { "spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=none" })
class LiveMeetingTests {

	/** Tuesday. Every email was sent on the day before, so "tomorrow" is this day. */
	private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-12-29T08:00:00+07:00");

	private static final OffsetDateTime SENT = OffsetDateTime.parse("2026-12-28T16:00:00+07:00");

	/** {@code title} is a word of the title, or null when there is no meeting. {@code date} and {@code start} are null when they are unclear. */
	private record Case(String subject, String text, String title, String date, String start, Change change) {
	}

	private static final List<Case> CASES = List.of(
			new Case("Alpha meeting", "Hi, the Alpha meeting is tomorrow at 10:00 in Room 3. Lan", "alpha", "2026-12-29", "10:00", Change.NEW),
			new Case("Budget", "Can we do the budget review on Friday, 14:30 to 15:30? Minh", "budget", "2027-01-01", "14:30", Change.NEW),
			new Case("Họp nhóm", "Chào bạn, họp nhóm Sen lúc 9h30 sáng thứ Năm tại phòng 5 nhé. Hoa", "họp", "2026-12-31", "09:30", Change.NEW),
			new Case("Dentist", "Your appointment with Dr. Vu is confirmed for 6 January 2027, 3:15 pm.", "appointment", "2027-01-06", "15:15",
					Change.NEW),
			new Case("Beta sync", "The Beta sync moves from Wednesday 09:00 to Thursday 14:00.", "beta", "2026-12-31", "14:00", Change.MOVED),
			new Case("Kite demo cancelled", "The Kite demo on Wednesday at 11:00 is cancelled.", "kite", "2026-12-30", "11:00",
					Change.CANCELLED),
			new Case("Lunch?", "Let us have a project lunch sometime next week. I will tell you the day. Nam", "lunch", null, null, Change.NEW),
			new Case("Lotus workshop", "The Lotus workshop is on 12/01/2027 from 13:00 until 17:00, building B.", "lotus", "2027-01-12", "13:00",
					Change.NEW),
			new Case("Phỏng vấn", "Mời bạn tham gia buổi phỏng vấn ngày 05/01/2027 lúc 14:00 qua Google Meet.", "phỏng", "2027-01-05", "14:00",
					Change.NEW),
			new Case("Call", "Can you join a call about the Mango contract the day after tomorrow at 16:00?", "call", "2026-12-30", "16:00",
					Change.NEW),
			new Case("Orchid review", "The Orchid review on Thursday is now at 15:00 instead of 10:00.", "orchid", "2026-12-31", "15:00",
					Change.MOVED),
			new Case("Dời lịch", "Buổi họp Mai lúc 9h thứ Tư được dời sang 14h thứ Sáu nhé.", "mai", "2027-01-01", "14:00", Change.MOVED),
			new Case("Sorry", "Sorry, I have to push our Falcon call from tomorrow 10:00 to Monday, 4 January at 11:30.", "falcon",
					"2027-01-04", "11:30", Change.MOVED),
			new Case("New date", "The Violet planning of 5 January 2027 moves to 7 January 2027. The time stays 09:00.", "violet", "2027-01-07",
					"09:00", Change.MOVED),
			new Case("Your invoice", "Your invoice of 28 December is ready. Please pay before 10 January 2027.", null, null, null, null),
			new Case("New year sale", "50% off everything until Thursday 23:59! Shop now.", null, null, null, null),
			new Case("Notes of the Delta meeting", "Here are the notes of the Delta meeting of last Friday at 10:00. Thanks for coming.", null,
					null, null, null),
			new Case("Build failed", "Build 482 failed on 28/12/2026 at 15:42. See the log.", null, null, null, null),
			new Case("Report", "Please send me the report by tomorrow 17:00. Hoa", null, null, null, null));

	@Autowired
	private ModelClient model;

	@Test
	void findsTheMeetingsAndMakesUpNone() {
		MeetingReader reader = new MeetingReader(model);
		ZoneId zone = ZoneId.of("Asia/Ho_Chi_Minh");
		List<Boolean> right = CASES.parallelStream().map(one -> {
			List<Found> found = reader.read(List.of(new Source("E1", "m1", "Lan <lan@example.com>", one.subject(), SENT.toInstant(), one.text())),
					Asked.NOTHING, NOW.toInstant(), zone, ModelCallListener.NONE, RunBudgets.defaults()).orElse(null);
			boolean asExpected = found != null && ((one.title() == null) ? found.isEmpty() : found.size() == 1 && fits(one, found.getFirst()));
			System.out.println("Live meeting: " + (asExpected ? "right" : "WRONG") + " | " + one.subject() + " | "
					+ ((found == null) ? "no answer"
							: found.stream().map(meeting -> meeting.title() + ", " + meeting.date() + " " + meeting.start() + "-" + meeting.end()
									+ ", " + meeting.location() + ", " + meeting.change() + ", from " + meeting.oldDate() + " " + meeting.oldStart()).toList()));
			return asExpected;
		}).toList();

		assertThat(right.stream().filter(Boolean::booleanValue).count()).isGreaterThanOrEqualTo(14);
	}

	private static boolean fits(Case one, Found found) {
		boolean day = (one.date() != null) ? LocalDate.parse(one.date()).equals(found.date()) : found.date() == null || found.start() == null;
		boolean time = one.start() == null || LocalTime.parse(one.start()).equals(found.start()) || one.change() == Change.CANCELLED;
		return found.change() == one.change() && found.title().toLowerCase().contains(one.title()) && (day || one.change() == Change.CANCELLED)
				&& time;
	}

}
