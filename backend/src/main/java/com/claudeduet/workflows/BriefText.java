package com.claudeduet.workflows;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.connectors.SourceType;
import com.claudeduet.persistence.KeptEmail.Priority;
import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.BriefFacts.Meeting;
import com.claudeduet.workflows.BriefWriter.Action;
import com.claudeduet.workflows.BriefWriter.Written;

/**
 * Puts the brief together: headings, times, titles and source numbers come from code, the sentences from the model. The
 * numbers count the sources in the order in which the text names them.
 */
final class BriefText {

	/** The fixed words in one language. */
	private record Words(String notRead, String today, String meetings, String noMeetings, String meetingsUnknown,
			String allDay, String unknownTime, String clash, String over, String noTitle, String emails, String noEmails,
			String emailsUnknown, String from, String unknownSender, String uncertain, String actions, String noActions,
			String more, String low, String suspicious, String onlyEmails, String onlyMeetings) {
	}

	private static final Words ENGLISH = new Words("Could not read %s.", "Today", "Meetings", "No events today",
			"Unknown, because Google Calendar could not be read", "All day", "unknown", "clash with", "over", "no title",
			"Emails that need you", "No email needs you", "Unknown, because Gmail could not be read", "from",
			"unknown sender", "uncertain", "Next actions", "Nothing to do", "For information", "Emails of low priority: %d",
			"Suspicious, be careful:", "Only the newest %d emails were read; there are more",
			"Only the first %d events were read; there are more");

	private static final Words VIETNAMESE = new Words("Không đọc được %s.", "Hôm nay", "Cuộc họp",
			"Hôm nay không có sự kiện nào", "Chưa rõ, vì không đọc được Google Calendar", "Cả ngày", "chưa rõ", "trùng giờ với",
			"đã qua", "không có tiêu đề", "Email cần bạn xử lý", "Không có email nào cần bạn xử lý",
			"Chưa rõ, vì không đọc được Gmail", "từ", "không rõ người gửi", "chưa chắc chắn", "Việc nên làm",
			"Không có việc nào", "Thông tin thêm", "Email ưu tiên thấp: %d", "Đáng ngờ, hãy cẩn thận:",
			"Chỉ đọc %d email mới nhất; vẫn còn nữa", "Chỉ đọc %d sự kiện đầu tiên; vẫn còn nữa");

	/**
	 * What the brief is made of.
	 * @param wholeBrief false when only the emails are shown
	 * @param emails all of them, each with a ranking
	 */
	record Content(boolean wholeBrief, LocalDate today, List<Meeting> meetings, boolean moreMeetings, List<Mail> emails,
			boolean moreEmails, Set<SourceType> missing, Written written) {
	}

	private final Content content;

	private final Words words;

	private final StringBuilder text = new StringBuilder();

	/** Number of each source, by source ID. */
	private final Map<String, Integer> numbers = new LinkedHashMap<>();

	BriefText(Content content) {
		this.content = content;
		this.words = content.written().language().equals("vi") ? VIETNAMESE : ENGLISH;
		content.missing().stream().sorted().forEach(source -> line(words.notRead().formatted(source.label())));
		if (content.wholeBrief()) {
			section(words.today() + ": " + content.written().today().strip());
			meetings();
		}
		emails();
		if (content.wholeBrief()) {
			actions();
		}
		information();
	}

	/** High ones first, each level in the order of the mailbox. These are the ones that the model writes about. */
	static List<Mail> shown(List<Mail> emails) {
		List<Mail> shown = new ArrayList<>();
		for (Priority priority : List.of(Priority.HIGH, Priority.NORMAL)) {
			emails.stream().filter(mail -> mail.ranking().priority() == priority).forEach(shown::add);
		}
		return shown;
	}

	/** Source IDs in the order of their numbers, from 1. */
	List<String> sources() {
		return List.copyOf(numbers.keySet());
	}

	@Override
	public String toString() {
		return text.toString().strip();
	}

	private void meetings() {
		section(words.meetings());
		if (content.missing().contains(SourceType.CALENDAR)) {
			line("- " + words.meetingsUnknown());
			return;
		}
		if (content.meetings().isEmpty()) {
			line("- " + words.noMeetings());
		}
		Map<String, Meeting> byLabel = content.meetings().stream().collect(Collectors.toMap(Meeting::label, one -> one));
		for (Meeting meeting : content.meetings()) {
			List<String> marks = new ArrayList<>();
			if (!meeting.clashes().isEmpty()) {
				marks.add(words.clash() + " "
						+ meeting.clashes().stream().map(byLabel::get).map(this::title).collect(Collectors.joining(", ")));
			}
			if (meeting.over()) {
				marks.add(words.over());
			}
			line("- " + time(meeting) + " " + title(meeting) + (marks.isEmpty() ? "" : " (" + String.join("; ", marks) + ")")
					+ cite(List.of(meeting.id())));
			content.written()
				.meetingNotes()
				.stream()
				.filter(note -> note.meeting().equals(meeting.label()))
				.forEach(note -> line("  " + note.note().strip() + cite(ids(List.of(note.meeting(), note.email())))));
		}
		if (content.moreMeetings()) {
			line("- " + words.onlyMeetings().formatted(content.meetings().size()));
		}
	}

	private String time(Meeting meeting) {
		if (meeting.allDay()) {
			return words.allDay();
		}
		String start = meeting.startText(content.today());
		String end = meeting.endText(content.today());
		return ((start != null) ? start : words.unknownTime()) + "–" + ((end != null) ? end : words.unknownTime());
	}

	private String title(Meeting meeting) {
		return '"' + (meeting.title().isBlank() ? words.noTitle() : meeting.title().strip()) + '"';
	}

	private void emails() {
		section(words.emails());
		if (content.missing().contains(SourceType.GMAIL)) {
			line("- " + words.emailsUnknown());
			return;
		}
		List<Mail> shown = shown(content.emails());
		if (shown.isEmpty()) {
			line("- " + words.noEmails());
		}
		for (Mail mail : shown) {
			line("- " + name(mail) + ": " + content.written().line(mail.label())
					+ (mail.ranking().uncertain() ? " (" + words.uncertain() + ")" : "") + cite(List.of(mail.id())));
		}
		if (content.moreEmails()) {
			line("- " + words.onlyEmails().formatted(content.emails().size()));
		}
	}

	private String name(Mail mail) {
		return '"' + ((mail.subject() != null) ? mail.subject() : words.noTitle()) + "\" " + words.from() + " "
				+ ((mail.sender() != null) ? mail.sender() : words.unknownSender());
	}

	private void actions() {
		section(words.actions());
		List<Action> actions = content.written().nextActions();
		if (actions.isEmpty()) {
			line("- " + words.noActions());
		}
		for (int i = 0; i < actions.size(); i++) {
			line((i + 1) + ". " + actions.get(i).action().strip() + cite(ids(actions.get(i).labels())));
		}
	}

	private void information() {
		List<Mail> suspicious = content.emails().stream().filter(mail -> mail.ranking().suspicious()).toList();
		long low = content.emails()
			.stream()
			.filter(mail -> mail.ranking().priority() == Priority.LOW && !mail.ranking().suspicious())
			.count();
		if (low == 0 && suspicious.isEmpty()) {
			return;
		}
		section(words.more());
		if (low > 0) {
			line("- " + words.low().formatted(low));
		}
		for (Mail mail : suspicious) {
			line("- " + words.suspicious() + " " + name(mail) + ": " + mail.ranking().reason() + cite(List.of(mail.id())));
		}
	}

	private List<String> ids(Collection<String> labels) {
		Map<String, String> ids = new LinkedHashMap<>();
		content.meetings().forEach(meeting -> ids.put(meeting.label(), meeting.id()));
		content.emails().forEach(mail -> ids.put(mail.label(), mail.id()));
		return labels.stream().distinct().map(ids::get).toList();
	}

	private String cite(List<String> ids) {
		return " " + ids.stream()
			.map(id -> "[" + numbers.computeIfAbsent(id, one -> numbers.size() + 1) + "]")
			.collect(Collectors.joining());
	}

	private void section(String heading) {
		text.append('\n').append(heading).append('\n');
	}

	private void line(String line) {
		text.append(line).append('\n');
	}

}
