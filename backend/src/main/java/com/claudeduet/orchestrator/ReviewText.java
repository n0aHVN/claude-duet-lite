package com.claudeduet.orchestrator;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.claudeduet.agent.Finding.Checked;
import com.claudeduet.agent.WorkerResult;
import com.claudeduet.agent.WorkerResult.Gap;
import com.claudeduet.agent.WorkerResult.Reason;
import com.claudeduet.agent.WorkerResult.Status;
import com.claudeduet.grounding.ReadItems;
import com.claudeduet.orchestrator.FindingPairs.About;
import com.claudeduet.orchestrator.FindingPairs.Pair;
import com.claudeduet.orchestrator.FindingPairs.Relation;
import com.claudeduet.persistence.Evidence;

/**
 * Writes the report of a review: everything but the statements of the checked findings comes from code. Both sides of a
 * disagreement are shown and none is chosen. The numbers count the sources in the order in which the text names them.
 */
final class ReviewText {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");

	private static final DateTimeFormatter DAY_AND_YEAR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

	/** How the entries of {@link ReadItems} write a time. */
	private static final DateTimeFormatter LISTED = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	/** Something like [E1] or [3] in a statement would look like a source of the report. */
	private static final String LABELS = "\\s*\\[[A-Z]?\\d+(,\\s*[A-Z]?\\d+)*\\]";

	/** The fixed words in one language. */
	private record Words(String days, String topic, String allTopics, String emails, String calendar, String nothing,
			String failed, String emailHelper, String calendarHelper, String uncertain, String disagree, String noDisagreement,
			String oneSided, String notCompared, String oneFailed, String unfinished, Map<About, String> about, String emailFrom,
			String unknownSender, String unknownDate, String lastChange, String noChoice, String agree, String missing,
			String didNotFinish, String moreEmails, String moreEvents, String emailsNotRead, String eventsNotRead,
			String moreAboutTopic, String onlyPreviews, String moreFindings, String eventsLeftOut, String uncertainCount, String noTitle,
			String unknownTime, String allDay, String bothFailed, String tryAgain, Map<Reason, String> reasons) {
	}

	private static final Words ENGLISH = new Words("Days: emails %s, events %s", "Topic: %s", "All topics", "Emails",
			"Calendar", "Nothing found", "Unknown: %s failed, %s", "the email helper", "the calendar helper", "uncertain",
			"Emails and calendar disagree", "No disagreement was found in what was read",
			"Nothing to compare, because not both sides have findings", "Not compared, because this step failed",
			"Not compared, because one helper failed", "Nothing can be said for sure, because not everything was read",
			Map.of(About.TIME, "Time of %s", About.PLACE, "Place of %s", About.STATE, "State of %s"), "Email from %s",
			"unknown sender", "date not known", "Calendar, last changed %s", "I did not choose; please check which one is right.",
			"Emails and calendar agree", "Missing or uncertain", "%s did not finish: %s", "%s had more emails than were read",
			"%s had more events than were read", "Emails of %s were not read", "Events of %s were not read",
			"There are more emails about the topic than were read", "Some emails were seen only as a short preview",
			"%s had more findings than fit here", "Some events that were read are not listed here and were not compared",
			"Findings marked as uncertain: %d", "(no title)", "time not known", "all day",
			"I could not finish this review.", "Please try again.",
			Map.of(Reason.OUT_OF_TIME, "it took too long", Reason.STEP_LIMIT, "it needed too many steps", Reason.TOKEN_LIMIT,
					"there was too much to read", Reason.COST_LIMIT, "it became too expensive", Reason.RETRIEVAL_FAILED,
					"it could not read its source", Reason.MODEL_FAILED, "the AI model gave no answer", Reason.INVALID_OUTPUT,
					"its answer had a wrong form", Reason.NO_EVIDENCE, "none of its findings could be proven"));

	private static final Words VIETNAMESE = new Words("Ngày: email %s, sự kiện %s", "Chủ đề: %s", "Mọi chủ đề", "Email", "Lịch",
			"Không tìm thấy gì", "Chưa rõ: %s bị lỗi, %s", "trợ lý email", "trợ lý lịch", "chưa chắc chắn",
			"Email và lịch không khớp", "Không thấy điểm nào không khớp trong những gì đã đọc",
			"Không có gì để so sánh, vì không phải cả hai bên đều có thông tin", "Chưa so sánh được, vì bước này bị lỗi",
			"Chưa so sánh được, vì một trợ lý bị lỗi", "Chưa thể nói chắc, vì chưa đọc hết",
			Map.of(About.TIME, "Giờ của %s", About.PLACE, "Địa điểm của %s", About.STATE, "Tình trạng của %s"), "Email từ %s",
			"không rõ người gửi", "không rõ ngày", "Lịch, thay đổi lần cuối %s",
			"Tôi không tự chọn; bạn hãy kiểm tra bên nào đúng.", "Email và lịch khớp nhau", "Còn thiếu hoặc chưa chắc",
			"%s chưa làm xong: %s", "%s còn nhiều email hơn số đã đọc", "%s còn nhiều sự kiện hơn số đã đọc",
			"Chưa đọc email ngày %s", "Chưa đọc sự kiện ngày %s", "Còn nhiều email về chủ đề này hơn số đã đọc",
			"Một số email chỉ được xem qua phần đầu ngắn", "%s có nhiều thông tin hơn số hiện ở đây",
			"Một số sự kiện đã đọc không được nêu ở đây và chưa được so sánh",
			"Số thông tin chưa chắc chắn: %d", "(không có tiêu đề)", "không rõ giờ", "cả ngày",
			"Tôi chưa làm xong được báo cáo này.", "Bạn hãy thử lại.",
			Map.of(Reason.OUT_OF_TIME, "mất quá nhiều thời gian", Reason.STEP_LIMIT, "cần quá nhiều bước", Reason.TOKEN_LIMIT,
					"có quá nhiều thứ phải đọc", Reason.COST_LIMIT, "tốn quá nhiều chi phí", Reason.RETRIEVAL_FAILED,
					"không đọc được nguồn", Reason.MODEL_FAILED, "model AI không trả lời", Reason.INVALID_OUTPUT,
					"câu trả lời sai định dạng", Reason.NO_EVIDENCE, "không thông tin nào chứng minh được"));

	/**
	 * What the report is made of.
	 * @param now in the zone of the user
	 * @param pairs null when nothing was compared
	 */
	record Content(ReviewScope scope, ZonedDateTime now, WorkerResult emails, WorkerResult events, List<Pair> pairs) {

		boolean bothHaveFindings() {
			return !emails.findings().isEmpty() && !events.findings().isEmpty();
		}

		private boolean anyIs(Status status) {
			return emails.status() == status || events.status() == status;
		}

	}

	/** What a source number stands for. */
	record Source(ReadItems items, String label) {

		private Evidence details() {
			return items.evidence(null, 0, label);
		}

	}

	/** {@code email} and {@code event} are source numbers. */
	record Disagreement(About about, int email, int event) {
	}

	private final Content content;

	private final Words words;

	private final StringBuilder text = new StringBuilder();

	/** By source ID, in the order of their numbers. */
	private final Map<String, Source> sources = new LinkedHashMap<>();

	private final List<Disagreement> disagreements = new ArrayList<>();

	private final Map<String, Checked> byLabel = new LinkedHashMap<>();

	ReviewText(Content content) {
		this.content = content;
		this.words = words(content.scope());
		content.emails().findings().forEach(finding -> byLabel.put(finding.label(), finding));
		content.events().findings().forEach(finding -> byLabel.put(finding.label(), finding));
		days();
		emails();
		calendar();
		disagreementsPart();
		agreements();
		missing();
	}

	private static Words words(ReviewScope scope) {
		return scope.language().equals("vi") ? VIETNAMESE : ENGLISH;
	}

	/** What the user reads when no worker has anything to show. */
	static String failure(ReviewScope scope, Reason emails, Reason events) {
		Words words = words(scope);
		return String.join("\n", words.bothFailed(),
				"- " + capital(words.didNotFinish().formatted(words.emailHelper(), words.reasons().get(emails))),
				"- " + capital(words.didNotFinish().formatted(words.calendarHelper(), words.reasons().get(events))),
				words.tryAgain());
	}

	/** In the order of their numbers, from 1. */
	List<Source> sources() {
		return List.copyOf(sources.values());
	}

	List<Disagreement> disagreements() {
		return List.copyOf(disagreements);
	}

	@Override
	public String toString() {
		return text.toString().strip();
	}

	private void days() {
		ReviewScope scope = content.scope();
		line(words.days().formatted(days(scope.emails().firstDay(), scope.emails().lastDay()),
				days(scope.events().firstDay(), scope.events().lastDay())) + " · "
				+ ((scope.topic() != null) ? words.topic().formatted(scope.topic()) : words.allTopics()));
	}

	private void emails() {
		section(words.emails());
		for (Checked finding : content.emails().findings()) {
			line("- " + statement(finding) + mark(finding) + cite(content.emails(), finding));
		}
		nothing(content.emails(), words.emailHelper());
	}

	/** Two findings about one event are one line. */
	private void calendar() {
		section(words.calendar());
		Set<String> lines = new LinkedHashSet<>();
		for (Checked finding : content.events().findings()) {
			Evidence event = first(content.events(), finding).details();
			lines.add("- " + when(event) + " " + title(event) + mark(finding) + cite(content.events(), finding));
		}
		lines.forEach(this::line);
		nothing(content.events(), words.calendarHelper());
	}

	private void nothing(WorkerResult result, String helper) {
		if (result.status() == Status.FAILED) {
			line("- " + words.failed().formatted(helper, words.reasons().get(result.reason())));
		}
		else if (result.findings().isEmpty()) {
			line("- " + words.nothing());
		}
	}

	private void disagreementsPart() {
		section(words.disagree());
		if (content.pairs() == null) {
			line("- " + (content.anyIs(Status.FAILED) ? words.oneFailed()
					: content.bothHaveFindings() ? words.notCompared() : words.oneSided()));
			return;
		}
		Map<String, List<Pair>> groups = grouped(Relation.DISAGREE);
		if (groups.isEmpty()) {
			line("- " + (content.anyIs(Status.LIMIT_REACHED) ? words.unfinished() : words.noDisagreement()));
		}
		groups.values().forEach(this::disagreement);
	}

	/** All emails that say something else than one event about one thing. */
	private void disagreement(List<Pair> pairs) {
		About about = pairs.getFirst().about();
		Checked event = byLabel.get(pairs.getFirst().event());
		Source inCalendar = first(content.events(), event);
		Evidence details = inCalendar.details();
		String start = "- " + words.about().get(about).formatted(title(details)) + ". ";
		for (Checked email : pairs.stream().map(pair -> byLabel.get(pair.email())).distinct().toList()) {
			line(start + words.emailFrom().formatted(senders(email)) + ": " + statement(email) + cite(content.emails(), email));
			start = "  ";
			disagreements.add(new Disagreement(about, number(first(content.emails(), email)), number(inCalendar)));
		}
		line("  " + words.lastChange().formatted(changed(inCalendar)) + ": " + said(event, inCalendar, details, about)
				+ cite(content.events(), event));
		line("  " + words.noChoice());
	}

	/** What the calendar says, as far as possible from the event itself. */
	private String said(Checked finding, Source source, Evidence event, About about) {
		return switch (about) {
			case TIME -> when(event);
			case PLACE -> source.items().detail(source.label(), "location").orElseGet(() -> statement(finding));
			case STATE -> statement(finding);
		};
	}

	/** Not in a report where something was not read: it would sound as if all was well. */
	private void agreements() {
		if (content.pairs() == null || content.anyIs(Status.LIMIT_REACHED) || content.anyIs(Status.FAILED)) {
			return;
		}
		Set<String> disputed = grouped(Relation.DISAGREE).keySet();
		Map<String, List<Pair>> groups = grouped(Relation.AGREE);
		groups.keySet().removeAll(disputed);
		if (groups.isEmpty()) {
			return;
		}
		section(words.agree());
		for (List<Pair> pairs : groups.values()) {
			Checked event = byLabel.get(pairs.getFirst().event());
			StringBuilder cited = new StringBuilder();
			pairs.stream().map(pair -> byLabel.get(pair.email())).distinct()
				.forEach(email -> cited.append(cite(content.emails(), email)));
			line("- " + words.about().get(pairs.getFirst().about()).formatted(title(first(content.events(), event).details()))
					+ cited + cite(content.events(), event));
		}
	}

	/** By event and thing, because several emails can speak about the same one. */
	private Map<String, List<Pair>> grouped(Relation relation) {
		return content.pairs()
			.stream()
			.filter(pair -> pair.relation() == relation)
			.collect(Collectors.groupingBy(pair -> byLabel.get(pair.event()).finding().sources().getFirst() + " " + pair.about(),
					LinkedHashMap::new, Collectors.toList()));
	}

	private void missing() {
		List<String> lines = new ArrayList<>();
		gaps(lines, content.emails(), words.emailHelper(), words.moreEmails(), words.emailsNotRead());
		gaps(lines, content.events(), words.calendarHelper(), words.moreEvents(), words.eventsNotRead());
		long uncertain = byLabel.values().stream().filter(finding -> finding.finding().uncertain()).count();
		if (uncertain > 0) {
			lines.add(words.uncertainCount().formatted(uncertain));
		}
		if (!lines.isEmpty()) {
			section(words.missing());
			lines.forEach(line -> line("- " + line));
		}
	}

	private void gaps(List<String> lines, WorkerResult result, String helper, String more, String notRead) {
		if (result.status() == Status.LIMIT_REACHED) {
			lines.add(capital(words.didNotFinish().formatted(helper, words.reasons().get(result.reason()))));
		}
		ranges(result, Gap.Kind.MORE_THAT_DAY).ifPresent(days -> lines.add(more.formatted(days)));
		ranges(result, Gap.Kind.DAY_NOT_READ).ifPresent(days -> lines.add(notRead.formatted(days)));
		Map.of(Gap.Kind.MORE_ABOUT_TOPIC, words.moreAboutTopic(), Gap.Kind.MORE_TO_OPEN, words.onlyPreviews(),
				Gap.Kind.MORE_FINDINGS, capital(words.moreFindings().formatted(helper)), Gap.Kind.EVENTS_LEFT_OUT, words.eventsLeftOut())
			.entrySet()
			.stream()
			.filter(entry -> result.gaps().stream().anyMatch(gap -> gap.kind() == entry.getKey()))
			.sorted(Map.Entry.comparingByKey())
			.forEach(entry -> lines.add(entry.getValue()));
	}

	/** Such as "22/12–24/12, 28/12". */
	private Optional<String> ranges(WorkerResult result, Gap.Kind kind) {
		List<LocalDate> days = result.gaps()
			.stream()
			.filter(gap -> gap.kind() == kind && gap.day() != null)
			.map(Gap::day)
			.distinct()
			.sorted()
			.toList();
		List<String> ranges = new ArrayList<>();
		for (int first = 0, last = 0; first < days.size(); first = ++last) {
			while (last + 1 < days.size() && days.get(last + 1).equals(days.get(last).plusDays(1))) {
				last++;
			}
			ranges.add(days(days.get(first), days.get(last)));
		}
		return ranges.isEmpty() ? Optional.empty() : Optional.of(String.join(", ", ranges));
	}

	private String senders(Checked finding) {
		return finding.finding().sources().stream().distinct().map(label -> {
			Evidence email = content.emails().items().evidence(null, 0, label);
			return sender(email.getSender()) + ", "
					+ ((email.getSentAt() != null) ? moment(email.getSentAt()) : words.unknownDate());
		}).collect(Collectors.joining("; "));
	}

	/** The source line below the reply shows the whole address. */
	private String sender(String from) {
		if (from == null || from.isBlank()) {
			return words.unknownSender();
		}
		String name = from.replaceFirst("\\s*<[^<>]*>\\s*$", "").strip();
		return name.isEmpty() ? from.strip() : name;
	}

	private String changed(Source event) {
		return event.items().detail(event.label(), "updated").map(time -> {
			try {
				LocalDateTime changed = LocalDateTime.parse(time, LISTED);
				return day(changed.toLocalDate()) + " " + TIME.format(changed);
			}
			catch (DateTimeException ex) {
				return null;
			}
		}).orElse("(" + words.unknownDate() + ")");
	}

	private String when(Evidence event) {
		if (event.getStartsAt() == null) {
			return words.unknownTime();
		}
		if (Boolean.TRUE.equals(event.getAllDay())) {
			LocalDate first = event.getStartsAt().atZone(ZoneOffset.UTC).toLocalDate();
			// The end is the day after the last one
			LocalDate last = (event.getEndsAt() != null) ? event.getEndsAt().atZone(ZoneOffset.UTC).toLocalDate().minusDays(1)
					: first;
			return days(first, last.isBefore(first) ? first : last) + " " + words.allDay();
		}
		String start = moment(event.getStartsAt());
		if (event.getEndsAt() == null) {
			return start;
		}
		boolean sameDay = local(event.getStartsAt()).toLocalDate().equals(local(event.getEndsAt()).toLocalDate());
		return start + "–" + (sameDay ? TIME.format(local(event.getEndsAt())) : moment(event.getEndsAt()));
	}

	private String title(Evidence event) {
		return (event.getTitle() == null || event.getTitle().isBlank()) ? words.noTitle() : '"' + event.getTitle().strip() + '"';
	}

	private ZonedDateTime local(Instant time) {
		return time.atZone(content.now().getZone());
	}

	private String moment(Instant time) {
		return day(local(time).toLocalDate()) + " " + TIME.format(local(time));
	}

	/** With the year when it could be mistaken for another one. */
	private String day(LocalDate day) {
		LocalDate today = content.now().toLocalDate();
		return (day.isAfter(today.minusMonths(6)) && day.isBefore(today.plusMonths(6)) ? DAY : DAY_AND_YEAR).format(day);
	}

	private String days(LocalDate first, LocalDate last) {
		return first.equals(last) ? day(first) : day(first) + "–" + day(last);
	}

	private String statement(Checked finding) {
		return finding.finding().statement().replaceAll(LABELS, "").strip();
	}

	private String mark(Checked finding) {
		return finding.finding().uncertain() ? " (" + words.uncertain() + ")" : "";
	}

	private static Source first(WorkerResult result, Checked finding) {
		return new Source(result.items(), finding.finding().sources().getFirst());
	}

	private String cite(WorkerResult result, Checked finding) {
		return finding.finding().sources().stream().distinct().map(label -> new Source(result.items(), label))
			.map(source -> " [" + number(source) + "]").collect(Collectors.joining());
	}

	/** A source gets its number when it is named for the first time. */
	private int number(Source source) {
		String id = source.items().ids().get(source.label());
		sources.putIfAbsent(id, source);
		return List.copyOf(sources.keySet()).indexOf(id) + 1;
	}

	private static String capital(String sentence) {
		return sentence.substring(0, 1).toUpperCase() + sentence.substring(1);
	}

	private void section(String heading) {
		text.append('\n').append(heading).append('\n');
	}

	private void line(String line) {
		text.append(line).append('\n');
	}

}
