package com.claudeduet.watch;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** What the user reads in a message of the email watch, in English or Vietnamese. Only {@link Line#text} comes from a model. */
enum WatchText {

	ENGLISH("Urgent: %d new email%s you.", "%d new email%s since the last update.", "Low priority", "Not classified",
			"Suspicious, be careful", "no subject", "unknown sender",
			"I was not running for more than 24 hours. I did not look at email from %s to %s.",
			"So many emails arrived while I was not running that I looked only at the newest ones, about 100.",
			"I could not judge these emails, so please look at them yourself:",
			Map.of(Problem.GMAIL, "I cannot read Gmail at the moment, so urgent email may appear late. I keep trying.",
					Problem.SIGN_IN,
					"I may not read Gmail any more, so I cannot tell you about urgent email. Please open the start page and connect Google again.",
					Problem.MODEL, "I cannot judge new email at the moment, so urgent email may appear late. I keep trying.",
					Problem.SIGNALS,
					"Google's signals about new email do not reach me at the moment, so urgent email may appear late. I keep trying.",
					Problem.SETUP,
					"I cannot tell you about urgent email, because the signals of Gmail are not set up correctly. The runbook of the app says how.")),

	VIETNAMESE("Khẩn cấp: %d email mới cần bạn xử lý.", "%d email mới kể từ lần cập nhật trước.", "Mức ưu tiên thấp", "Chưa phân loại",
			"Đáng ngờ, hãy cẩn thận", "không có tiêu đề", "không rõ người gửi",
			"Tôi đã không chạy hơn 24 giờ. Tôi không xem email từ %s đến %s.",
			"Có quá nhiều email đến khi tôi không chạy, nên tôi chỉ xem khoảng 100 email mới nhất.",
			"Tôi không đánh giá được những email này, bạn hãy tự xem nhé:",
			Map.of(Problem.GMAIL, "Hiện tôi không đọc được Gmail, nên email khẩn có thể hiện trễ. Tôi vẫn đang thử lại.",
					Problem.SIGN_IN,
					"Tôi không còn được phép đọc Gmail, nên không thể báo email khẩn. Hãy mở trang đầu và kết nối lại Google.",
					Problem.MODEL, "Hiện tôi không đánh giá được email mới, nên email khẩn có thể hiện trễ. Tôi vẫn đang thử lại.",
					Problem.SIGNALS,
					"Tín hiệu email mới của Google hiện không đến được tôi, nên email khẩn có thể hiện trễ. Tôi vẫn đang thử lại.",
					Problem.SETUP,
					"Tôi không thể báo email khẩn, vì tín hiệu của Gmail chưa được cài đặt đúng. Runbook của app có hướng dẫn."));

	/** A lasting failure. The user is told once, until it has worked again. */
	enum Problem {

		GMAIL, SIGN_IN, MODEL,
		/** Pub/Sub does not answer. */
		SIGNALS,
		/** A setting of the signals is missing, or Google refuses it. */
		SETUP

	}

	/** One email of a message. {@code text} is null when nobody wrote about it. {@code source} is its number among the sources. */
	record Line(String sender, String subject, String text, boolean suspicious, int source) {

		/** Without content, so that a log line reveals nothing. */
		@Override
		public String toString() {
			return "Line[" + source + "]";
		}

	}

	private static final Pattern VIETNAMESE_LETTER = Pattern.compile(
			"[àáảãạăằắẳẵặâầấẩẫậèéẻẽẹêềếểễệìíỉĩịòóỏõọôồốổỗộơờớởỡợùúủũụưừứửữựỳýỷỹỵđ]", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private final String urgent;

	private final String hourly;

	private final String low;

	private final String notClassified;

	private final String suspicious;

	private final String noSubject;

	private final String noSender;

	private final String notWatched;

	private final String tooMany;

	private final String notJudged;

	private final Map<Problem, String> problems;

	WatchText(String urgent, String hourly, String low, String notClassified, String suspicious, String noSubject, String noSender,
			String notWatched, String tooMany, String notJudged, Map<Problem, String> problems) {
		this.urgent = urgent;
		this.hourly = hourly;
		this.low = low;
		this.notClassified = notClassified;
		this.suspicious = suspicious;
		this.noSubject = noSubject;
		this.noSender = noSender;
		this.notWatched = notWatched;
		this.tooMany = tooMany;
		this.notJudged = notJudged;
		this.problems = problems;
	}

	/** By what the user typed last, or null. Vietnamese letters mean Vietnamese. */
	static WatchText of(String typed) {
		return (typed != null && VIETNAMESE_LETTER.matcher(typed).find()) ? VIETNAMESE : ENGLISH;
	}

	/** The name of the language for a prompt. */
	String language() {
		return (this == ENGLISH) ? "English" : "Vietnamese";
	}

	/** Stands where the ranking prompt expects a request, because it writes its reasons in that language. */
	String question() {
		return (this == ENGLISH) ? "Which of my new emails are urgent?" : "Email mới nào của tôi cần xử lý gấp?";
	}

	String urgent(List<Line> emails) {
		return heading(urgent, emails.size(), " needs", "s need") + lines(emails);
	}

	/** Each list can be empty, but not all of them. */
	String hourly(List<Line> normal, List<Line> low, List<Line> notClassified) {
		return heading(hourly, normal.size() + low.size() + notClassified.size(), "", "s") + lines(normal) + part(this.low, low)
				+ part(this.notClassified, notClassified);
	}

	private String heading(String text, int count, String one, String several) {
		return (this == ENGLISH) ? text.formatted(count, (count == 1) ? one : several) : text.formatted(count);
	}

	private String part(String title, List<Line> emails) {
		return emails.isEmpty() ? "" : "\n" + title + lines(emails);
	}

	private String lines(List<Line> emails) {
		return emails.stream().map(email -> "\n- " + line(email)).collect(Collectors.joining());
	}

	private String line(Line email) {
		return (email.suspicious() ? suspicious + ": " : "") + name(email.sender()) + ", \""
				+ ((email.subject() == null || email.subject().isBlank()) ? noSubject : plain(email.subject())) + '"'
				+ ((email.text() != null) ? ": " + plain(email.text()) : "") + " [" + email.source() + "]";
	}

	/** The name in front of the address, or the address when there is none. */
	private String name(String sender) {
		if (sender == null || sender.isBlank()) {
			return noSender;
		}
		String name = plain(sender.replaceFirst("<[^<>]*>\\s*$", "").replace("\"", ""));
		return name.isEmpty() ? plain(sender.replaceAll("[<>]", "")) : name;
	}

	/** On one line, so that no text of an email can look like another line of the message. */
	private static String plain(String text) {
		return text.replaceAll("[\\s\\p{Z}\\p{Cc}]+", " ").strip();
	}

	String notWatched(Instant from, Instant to, ZoneId zone) {
		return notWatched.formatted(TIME.format(from.atZone(zone)), TIME.format(to.atZone(zone)));
	}

	String tooMany() {
		return tooMany;
	}

	String notJudged(List<Line> emails) {
		return notJudged + lines(emails);
	}

	String problem(Problem problem) {
		return problems.get(problem);
	}

}
