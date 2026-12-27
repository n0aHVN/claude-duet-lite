package com.claudeduet.evaluation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.claudeduet.connectors.gmail.KeptEmails.Ranking;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OpenRouterClient;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.workflows.BriefFacts;
import com.claudeduet.workflows.BriefFacts.Mail;
import com.claudeduet.workflows.EmailRanker;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Ranks the made-up emails in evaluation/email-priority in one call, as the daily brief does, and saves a report. It is a
 * separate program, so it needs no database and no Google settings.
 */
public class PriorityCases {

	private static final String RUBRIC = "/skills/morning-brief/references/priority-rubric.md";

	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private static final String NOW = "2026-12-28 09:00, Monday";

	private static final String MEETINGS = """
			[ { "label" : "M1", "title" : "Alpha", "start" : "14:00", "end" : "15:00", "over" : false, "clashes_with" : [ ] } ]""";

	private final EmailRanker ranker;

	private final Path folder;

	public PriorityCases(EmailRanker ranker, Path folder) {
		this.ranker = ranker;
		this.folder = folder;
	}

	public static void main(String[] args) throws IOException {
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Settings.class).web(WebApplicationType.NONE)
			.bannerMode(Banner.Mode.OFF)
			.logStartupInfo(false)
			.run()) {
			context.getBean(OpenRouterClient.class).requireConfigured();
			new PriorityCases(context.getBean(EmailRanker.class), Path.of("../evaluation/email-priority")).run();
		}
		catch (ModelException ex) {
			System.out.println("NOT RUN: " + ex.getMessage());
		}
	}

	/** Not a component, so the main application does not pick it up. */
	@Import({ OpenRouterClient.class, EmailRanker.class })
	static class Settings {

	}

	/** The number of emails with the right priority. */
	public int run() throws IOException {
		JsonNode cases = JsonMapper.shared().readTree(Files.readString(folder.resolve("cases.json")));
		List<Mail> emails = new ArrayList<>();
		for (JsonNode sample : cases) {
			JsonNode email = sample.path("input");
			emails.add(new Mail("E" + (emails.size() + 1), "gmail:" + sample.path("id").asString(), email.path("sender").asString(),
					email.path("subject").asString(), "2026-12-28T08:00:00+07:00", email.path("text").asString(), true, null));
		}
		Map<String, Ranking> rankings = ranker
			.rank(Map.of("rubric", rubric(), "now", NOW, "meetings", MEETINGS, "request", "Prepare my daily brief"), emails,
					BriefFacts.forModel(emails, ZONE), ModelCallListener.NONE, RunBudgets.defaults())
			.orElse(Map.of());

		List<String> report = new ArrayList<>(List.of("run at " + Instant.now().truncatedTo(ChronoUnit.SECONDS), ""));
		int right = 0;
		for (int i = 0; i < cases.size(); i++) {
			Ranking given = rankings.get(emails.get(i).label());
			JsonNode wanted = cases.get(i).path("expected");
			boolean same = given != null && given.priority().name().equalsIgnoreCase(wanted.path("priority").asString());
			right += same ? 1 : 0;
			report.add((same ? "right  " : "WRONG  ") + cases.get(i).path("id").asString() + ": "
					+ describe(wanted.path("priority").asString(), wanted.path("uncertain").asBoolean(), wanted.path("suspicious").asBoolean()));
			report.add("       " + ((given != null) ? "ranked " + describe(given.priority().name().toLowerCase(), given.uncertain(),
					given.suspicious()) + ": " + given.reason() : "no valid ranking"));
		}
		report.add("");
		report.add("right priority: " + right + " of " + cases.size());
		Files.writeString(folder.resolve("report.log"), String.join("\n", report) + "\n");
		report.forEach(System.out::println);
		return right;
	}

	private static String describe(String priority, boolean uncertain, boolean suspicious) {
		return priority + (uncertain ? ", uncertain" : "") + (suspicious ? ", suspicious" : "");
	}

	private static String rubric() throws IOException {
		try (InputStream file = PriorityCases.class.getResourceAsStream(RUBRIC)) {
			return new String(file.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

}
