package com.claudeduet.evaluation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.claudeduet.llm.CheckedCall.Attempt;
import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.Email;
import com.claudeduet.llm.EmailAnalysis;
import com.claudeduet.llm.EmailAnalyzer;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient.Reply;
import com.claudeduet.llm.ModelException;
import com.claudeduet.llm.OpenRouterClient;
import com.claudeduet.llm.OutputValidator.Result;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the made-up emails in evaluation/prompt-v1/emails through the prompt and saves the outputs and a log.
 * With the argument "check" it validates the saved outputs again without calling a model.
 * It is a separate program, so it needs no database and no Google settings.
 */
public class PromptSamples {

	private final EmailAnalyzer analyzer;

	private final Path folder;

	private final List<String> log = new ArrayList<>();

	public PromptSamples(EmailAnalyzer analyzer, Path folder) {
		this.analyzer = analyzer;
		this.folder = folder;
	}

	public static void main(String[] args) throws IOException {
		try (ConfigurableApplicationContext context = new SpringApplicationBuilder(Settings.class)
			.web(WebApplicationType.NONE)
			.bannerMode(Banner.Mode.OFF)
			.logStartupInfo(false)
			// Many calls run at once here, so a pause would leave many cases unmeasured.
			.run("--app.llm.pause-after=0")) {
			PromptSamples samples = new PromptSamples(context.getBean(EmailAnalyzer.class),
					Path.of("../evaluation/prompt-v1"));
			if (List.of(args).contains("check")) {
				samples.check();
			}
			else {
				context.getBean(OpenRouterClient.class).requireConfigured();
				samples.run();
			}
		}
		catch (ModelException ex) {
			System.out.println("NOT RUN: " + ex.getMessage());
		}
	}

	/** Not a component, so the main application does not pick it up. */
	@Import({ OpenRouterClient.class, EmailAnalyzer.class })
	static class Settings {

	}

	/** Calls the model for each email. Returns how many outputs are valid. */
	public int run() throws IOException {
		Files.createDirectories(folder.resolve("outputs"));
		header("model calls");
		int valid = 0;
		for (Path file : emails()) {
			JsonNode sample = JsonMapper.shared().readTree(Files.readString(file));
			line("");
			line(name(file));
			Files.deleteIfExists(output(file, ".json"));
			Files.deleteIfExists(output(file, ".invalid.txt"));
			try {
				Outcome<EmailAnalysis> outcome = analyzer.analyze(email(sample), ModelCallListener.NONE);
				for (Attempt<EmailAnalysis> attempt : outcome.attempts()) {
					Reply reply = attempt.reply();
					line("  model " + reply.modelId() + ", tokens " + reply.inputTokens() + " in / "
							+ reply.outputTokens() + " out, cost "
							+ ((reply.costUsd() != null) ? reply.costUsd().toPlainString() + " USD" : "not reported"));
					report(attempt.validation());
				}
				String content = outcome.last().reply().content();
				if (outcome.valid()) {
					valid++;
					Files.writeString(output(file, ".json"), pretty(content));
					compare(sample, content);
				}
				else {
					Files.writeString(output(file, ".invalid.txt"), content);
				}
			}
			catch (ModelException ex) {
				line("  CALL FAILED " + ex.getReason() + ": " + ex.getMessage());
			}
		}
		return finish(valid);
	}

	/** Validates the saved outputs again. Returns how many are valid. */
	public int check() throws IOException {
		header("saved outputs, no model call");
		int valid = 0;
		for (Path file : emails()) {
			line("");
			line(name(file));
			if (!Files.exists(output(file, ".json"))) {
				line("  MISSING no valid output saved");
				continue;
			}
			JsonNode sample = JsonMapper.shared().readTree(Files.readString(file));
			String content = Files.readString(output(file, ".json"));
			Result<EmailAnalysis> result = analyzer.check(content, email(sample));
			report(result);
			if (result.valid()) {
				valid++;
				compare(sample, content);
			}
		}
		line("");
		line(valid + " of " + emails().size() + " outputs valid");
		return valid;
	}

	private void header(String mode) {
		line("prompt " + analyzer.template().name() + " " + analyzer.template().version() + ", " + mode);
		line("sha256 " + analyzer.template().sha256());
		line("run at " + Instant.now().truncatedTo(ChronoUnit.SECONDS));
	}

	private void report(Result<?> result) {
		if (result.valid()) {
			line("  PASS json, schema, rules");
			return;
		}
		line("  FAIL at " + result.failedAt().name().toLowerCase());
		result.errors().forEach(error -> line("    - " + error));
	}

	/** A valid output can still be wrong, so the known answers are compared too. */
	private void compare(JsonNode sample, String content) {
		JsonNode actual = JsonMapper.shared().readTree(content);
		for (Map.Entry<String, JsonNode> expected : sample.path("expected").properties()) {
			String value = actual.at("/" + expected.getKey().replace('.', '/')).asString();
			String wanted = expected.getValue().asString();
			line("  " + (value.equals(wanted) ? "match    " : "MISMATCH ") + expected.getKey() + " = " + value
					+ (value.equals(wanted) ? "" : ", expected " + wanted));
		}
	}

	private int finish(int valid) throws IOException {
		line("");
		line(valid + " of " + emails().size() + " outputs valid");
		Files.writeString(folder.resolve("validator.log"), String.join("\n", log) + "\n");
		return valid;
	}

	private void line(String text) {
		log.add(text);
		System.out.println(text);
	}

	private List<Path> emails() throws IOException {
		try (Stream<Path> files = Files.list(folder.resolve("emails"))) {
			return files.sorted().toList();
		}
	}

	private Path output(Path email, String extension) {
		return folder.resolve("outputs").resolve(name(email) + extension);
	}

	private static String name(Path email) {
		return email.getFileName().toString().replace(".json", "");
	}

	private static Email email(JsonNode sample) {
		return new Email(sample.path("from").asString(), sample.path("subject").asString(),
				sample.path("body").asString(), ZonedDateTime.parse(sample.path("received_at").asString()));
	}

	private static String pretty(String json) {
		JsonMapper mapper = JsonMapper.shared();
		return mapper.writerWithDefaultPrettyPrinter().writeValueAsString(mapper.readTree(json)).replace("\r\n", "\n")
				+ "\n";
	}

}
