package com.claudeduet.security;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The backend can read, send an email that the user approved (ADR 0013) and create an event that the user approved
 * (ADR 0006), and move one that the user approved (ADR 0015). It cannot delete anything, or change mail. Every request of Google's libraries has its own
 * class, and a compiled class names all classes it uses. So the compiled code may name only these requests.
 */
class ReadOnlyTests {

	private static final Pattern GOOGLE_REQUEST = Pattern
		.compile("com/google/api/services/(?:gmail/Gmail|calendar/Calendar)\\$[\\w$]+");

	private static final Set<String> ALLOWED = Set.of("com/google/api/services/gmail/Gmail$Users$Messages$List",
			"com/google/api/services/gmail/Gmail$Users$Messages$Get",
			"com/google/api/services/gmail/Gmail$Users$Messages$Send",
			// Asks for signals about new email (ADR 0016); changes no email
			"com/google/api/services/gmail/Gmail$Users$Watch",
			"com/google/api/services/calendar/Calendar$Events$List",
			"com/google/api/services/calendar/Calendar$Events$Get",
			"com/google/api/services/calendar/Calendar$Events$Insert",
			"com/google/api/services/calendar/Calendar$Events$Patch");

	/** These send nothing by themselves. */
	private static final Set<String> HELPERS = Set.of("com/google/api/services/gmail/Gmail$Builder",
			"com/google/api/services/gmail/Gmail$Users", "com/google/api/services/gmail/Gmail$Users$Messages",
			"com/google/api/services/calendar/Calendar$Builder", "com/google/api/services/calendar/Calendar$Events");

	private static Set<String> requestsIn(Path root) throws IOException {
		Set<String> found = new TreeSet<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (Path file : files.filter(path -> path.toString().endsWith(".class")).toList()) {
				Matcher names = GOOGLE_REQUEST.matcher(Files.readString(file, StandardCharsets.ISO_8859_1));
				while (names.find()) {
					found.add(names.group());
				}
			}
		}
		found.removeAll(HELPERS);
		return found;
	}

	@Test
	void theBackendOnlyReadsSendsCreatesAndMoves() throws IOException {
		assertThat(requestsIn(Path.of("target", "classes"))).isEqualTo(new TreeSet<>(ALLOWED));
	}

	@Test
	void eachChangeHasOnePlace() throws IOException {
		assertThat(classesWith("Gmail$Users$Messages$Send")).containsExactly("GmailConnector.class");
		assertThat(classesWith("Gmail$Users$Watch")).containsExactly("GmailSignals.class");
		assertThat(classesWith("Calendar$Events$Insert")).containsExactly("CalendarConnector.class");
		assertThat(classesWith("Calendar$Events$Patch")).containsExactly("CalendarConnector.class");
	}

	private static List<String> classesWith(String request) throws IOException {
		try (Stream<Path> files = Files.walk(Path.of("target", "classes"))) {
			return files.filter(path -> path.toString().endsWith(".class"))
				.filter(path -> contains(path, request))
				.map(path -> path.getFileName().toString())
				.toList();
		}
	}

	private static boolean contains(Path file, String text) {
		try {
			return Files.readString(file, StandardCharsets.ISO_8859_1).contains(text);
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	@Test
	void asksGoogleOnlyForWhatItNeeds() throws IOException {
		String settings = Files.readString(Path.of("src", "main", "resources", "application.properties"));
		String scopes = settings.lines().filter(line -> line.contains("google.scope=")).findFirst().orElseThrow();

		assertThat(List.of(scopes.split("=", 2)[1].split(","))).containsExactlyInAnyOrder("openid", "email", "profile",
				"https://www.googleapis.com/auth/gmail.readonly", "https://www.googleapis.com/auth/gmail.send",
				"https://www.googleapis.com/auth/calendar.events.readonly", "https://www.googleapis.com/auth/calendar.events");
	}

}
