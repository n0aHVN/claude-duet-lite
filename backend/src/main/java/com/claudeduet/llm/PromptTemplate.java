package com.claudeduet.llm;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.claudeduet.llm.ModelClient.Message;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * One version of a prompt: {@code prompts/<name>/<version>/} with system.md, user.md and schema.json. A prompt whose
 * answer has no fixed form has no schema.json.
 */
public final class PromptTemplate {

	private static final Pattern VARIABLE = Pattern.compile("\\{\\{(\\w+)}}");

	private final String name;

	private final String version;

	private final String system;

	private final String user;

	private final JsonNode schema;

	private final String sha256;

	private PromptTemplate(String name, String version, String system, String user, String schema) {
		this.name = name;
		this.version = version;
		this.system = system;
		this.user = user;
		this.schema = schema.isEmpty() ? null : JsonMapper.shared().readTree(schema);
		this.sha256 = sha256(system + '\0' + user + '\0' + schema);
	}

	public static PromptTemplate load(String name, String version) {
		String folder = "/prompts/" + name + "/" + version + "/";
		return new PromptTemplate(name, version, read(folder + "system.md"), read(folder + "user.md"),
				(PromptTemplate.class.getResource(folder + "schema.json") != null) ? read(folder + "schema.json") : "");
	}

	/** Fills in the user message. Values are escaped, so they cannot open or close a tag. */
	public List<Message> render(Map<String, String> values) {
		Set<String> unused = new HashSet<>(values.keySet());
		// One pass: a value that itself contains {{...}} is not expanded.
		String filled = VARIABLE.matcher(user).replaceAll(match -> {
			String value = values.get(match.group(1));
			if (value == null) {
				throw new IllegalArgumentException("Missing prompt variable: " + match.group(1));
			}
			unused.remove(match.group(1));
			return Matcher.quoteReplacement(escape(value));
		});
		if (!unused.isEmpty()) {
			throw new IllegalArgumentException("Unexpected prompt variables: " + unused);
		}
		return List.of(new Message("system", system), new Message("user", filled));
	}

	static String escape(String value) {
		return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}

	static String unescape(String value) {
		return value.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
	}

	public String name() {
		return name;
	}

	public String version() {
		return version;
	}

	/** Null when the answer has no fixed form. */
	public JsonNode schema() {
		return schema;
	}

	/** Identifies the exact text of the prompt and schema. */
	public String sha256() {
		return sha256;
	}

	private static String read(String path) {
		try (InputStream in = PromptTemplate.class.getResourceAsStream(path)) {
			if (in == null) {
				throw new IllegalArgumentException("Prompt file not found: " + path);
			}
			// Git may change line endings; the hash must not depend on that.
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	/** For everything that must be recognised again without its text. */
	public static String sha256(String text) {
		try {
			return HexFormat.of()
				.formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
