package com.claudeduet.workflows;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.claudeduet.workflows.MeetingProposals.Note;
import com.claudeduet.workflows.MeetingReader.Found;

/** What the user reads about meetings in emails, in English or Vietnamese. Every word comes from code, except the titles. */
enum EventText {

	ENGLISH(Locale.ENGLISH, "Meetings for your calendar",
			"I found %d that your calendar does not have yet. Please check the card. Nothing is created before you press Approve and create.",
			"I could not look for meetings in your emails this time.",
			"I am not allowed to create calendar events yet. To get proposals here, open the start page, connect Google again and allow it.",
			"\"%s\" moves to %s. I did not change your calendar; please move it in Google Calendar.",
			"\"%s\" moves from %s to %s. I did not change your calendar; please move it in Google Calendar.",
			"\"%s\" is cancelled. I never delete events, so please remove it from your calendar yourself if it is there.",
			"When is \"%s\"? The email gives no clear day and start. Tell me both and I prepare the event.",
			"On which day is \"%s\"? The email gives no clear day. Tell me the day and the start and I prepare the event.",
			"What time does \"%s\" start on %s? The email gives no clear start. Tell me and I prepare the event.",
			"What time does \"%s\" start for you? The email gives its time in another time zone. Tell me the day and the start and I prepare the event.",
			"\"%s\" is already in your calendar.", "\"%s\" is already over.",
			"I cannot prepare \"%s\": an event has to end after its start, start within a year and last at most 24 hours.",
			"I could not read all of your calendar for %2$s, so I prepared no event for \"%1$s\".",
			"I also found \"%s\" on %s. Ask me to add it to your calendar."),

	VIETNAMESE(Locale.of("vi"), "Cuộc họp cho lịch của bạn",
			"Có %d cuộc họp chưa có trong lịch của bạn. Hãy kiểm tra thẻ. Chưa có gì được tạo trước khi bạn bấm Approve and create.",
			"Lần này tôi không tìm được cuộc họp trong email của bạn.",
			"Tôi chưa được phép tạo sự kiện trên lịch. Để nhận đề xuất ở đây, hãy mở trang đầu, kết nối lại Google và cho phép.",
			"\"%s\" dời sang %s. Tôi không thay đổi lịch của bạn; hãy tự dời trong Google Calendar.",
			"\"%s\" dời từ %s sang %s. Tôi không thay đổi lịch của bạn; hãy tự dời trong Google Calendar.",
			"\"%s\" đã bị hủy. Tôi không bao giờ xóa sự kiện, nên nếu có trong lịch, bạn hãy tự xóa.",
			"\"%s\" diễn ra khi nào? Email không ghi rõ ngày và giờ bắt đầu. Hãy cho tôi biết cả hai để tôi chuẩn bị sự kiện.",
			"\"%s\" diễn ra ngày nào? Email không ghi rõ ngày. Hãy cho tôi biết ngày và giờ bắt đầu để tôi chuẩn bị sự kiện.",
			"\"%s\" bắt đầu lúc mấy giờ vào %s? Email không ghi rõ giờ. Hãy cho tôi biết để tôi chuẩn bị sự kiện.",
			"\"%s\" bắt đầu lúc mấy giờ theo giờ của bạn? Email ghi giờ theo múi giờ khác. Hãy cho tôi biết ngày và giờ bắt đầu để tôi chuẩn bị sự kiện.",
			"\"%s\" đã có trong lịch của bạn.", "\"%s\" đã qua.",
			"Tôi không thể chuẩn bị \"%s\": sự kiện phải kết thúc sau khi bắt đầu, bắt đầu trong vòng một năm và dài tối đa 24 giờ.",
			"Tôi không đọc được toàn bộ lịch của bạn cho %2$s, nên không chuẩn bị sự kiện cho \"%1$s\".",
			"Tôi còn thấy \"%s\" vào %s. Hãy bảo tôi thêm vào lịch của bạn.");

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	private final DateTimeFormatter day;

	private final String heading;

	private final String proposed;

	private final String failed;

	private final String notAllowed;

	private final String movedTo;

	private final String moved;

	private final String cancelled;

	private final String noDayAndStart;

	private final String noDay;

	private final String noStart;

	private final String otherZone;

	private final String alreadyThere;

	private final String over;

	private final String notPossible;

	private final String unreadable;

	private final String more;

	EventText(Locale locale, String heading, String proposed, String failed, String notAllowed, String movedTo, String moved,
			String cancelled, String noDayAndStart, String noDay, String noStart, String otherZone, String alreadyThere,
			String over, String notPossible, String unreadable, String more) {
		this.day = DateTimeFormatter.ofPattern("EEEE dd/MM/yyyy", locale);
		this.heading = heading;
		this.proposed = proposed;
		this.failed = failed;
		this.notAllowed = notAllowed;
		this.movedTo = movedTo;
		this.moved = moved;
		this.cancelled = cancelled;
		this.noDayAndStart = noDayAndStart;
		this.noDay = noDay;
		this.noStart = noStart;
		this.otherZone = otherZone;
		this.alreadyThere = alreadyThere;
		this.over = over;
		this.notPossible = notPossible;
		this.unreadable = unreadable;
		this.more = more;
	}

	/** {@code language} as the brief has it, such as "vi". */
	static EventText of(String language) {
		return "vi".equals(language) ? VIETNAMESE : ENGLISH;
	}

	String heading() {
		return heading;
	}

	String proposed(int events) {
		return proposed.formatted(events);
	}

	String failed() {
		return failed;
	}

	String notAllowed() {
		return notAllowed;
	}

	/** One sentence or two about a meeting that is not on the card. */
	String line(Note note) {
		Found meeting = note.meeting();
		String title = meeting.title();
		return switch (note.kind()) {
			case MOVED -> (meeting.oldDate() == null && meeting.oldStart() == null)
					? movedTo.formatted(title, time(meeting.date(), meeting.start()))
					: moved.formatted(title, time(meeting.oldDate(), meeting.oldStart()), time(meeting.date(), meeting.start()));
			case CANCELLED -> cancelled.formatted(title);
			case UNCLEAR -> unclear(meeting);
			case ALREADY_THERE -> alreadyThere.formatted(title);
			case OVER -> over.formatted(title);
			case NOT_POSSIBLE -> notPossible.formatted(title);
			case CALENDAR_UNREADABLE -> unreadable.formatted(title, time(meeting.date(), null));
			case MORE -> more.formatted(title, time(meeting.date(), meeting.start()));
		};
	}

	private String unclear(Found meeting) {
		if (meeting.otherZone()) {
			return otherZone.formatted(meeting.title());
		}
		if (meeting.date() != null) {
			return noStart.formatted(meeting.title(), time(meeting.date(), null));
		}
		return ((meeting.start() != null) ? noDay : noDayAndStart).formatted(meeting.title());
	}

	/** At least one of them is known. */
	private String time(LocalDate date, LocalTime time) {
		return ((date != null) ? day.format(date) : "") + ((date != null && time != null) ? " " : "")
				+ ((time != null) ? TIME.format(time) : "");
	}

}
