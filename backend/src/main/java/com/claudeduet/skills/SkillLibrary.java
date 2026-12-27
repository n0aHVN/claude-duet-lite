package com.claudeduet.skills;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.claudeduet.skills.Skill.Text;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.error.YAMLException;

/**
 * The Skills that come with the app, in {@code skills/<name>/}. All of them are checked when the app starts, because
 * a mistake in these files is a programming error. Format: specs/004-daily-brief-skills/contracts/skill-format.md
 */
@Component
public class SkillLibrary {

	/** The tools that a Skill may ask for. CDL-11 builds them. */
	static final Set<String> KNOWN_TOOLS = Set.of("gmail_search_messages", "gmail_get_message", "calendar_list_events");

	/** The main text must stay shorter than this. */
	private static final int MAX_LINES = 500;

	private static final Pattern FILE = Pattern.compile("(?s)---\n(.*?)\n---\n(.*)");

	private static final Pattern NAME = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

	private static final Pattern LINK = Pattern.compile("\\]\\((references/[^)]+)\\)");

	private static final String MAIN_FILE = "SKILL.md";

	/** For people only. No model gets it. */
	private static final String CHANGES = "CHANGELOG.md";

	private record Entry(Skill skill, Map<String, Resource> files) {
	}

	private final Map<String, Entry> entries = new TreeMap<>();

	@Autowired
	public SkillLibrary() {
		this("classpath*:skills/");
	}

	SkillLibrary(String location) {
		Map<String, Map<String, Resource>> folders = new LinkedHashMap<>();
		for (Resource file : scan(location)) {
			String[] path = file.toString().replace('\\', '/').replaceAll(".*/skills/|]$", "").split("/", 2);
			if (path.length == 2 && folders.computeIfAbsent(path[0], name -> new TreeMap<>())
				.put(path[1], file) != null) {
				throw invalid(path[0], "it exists twice");
			}
		}
		folders.forEach((folder, files) -> entries.put(folder, new Entry(check(folder, files), Map.copyOf(files))));
		if (entries.isEmpty()) {
			throw new IllegalStateException("No Skill found");
		}
	}

	private static List<Resource> scan(String location) {
		try {
			return List.of(new PathMatchingResourcePatternResolver().getResources(location + "**/*.md"));
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static Skill check(String folder, Map<String, Resource> files) {
		Resource mainFile = files.get(MAIN_FILE);
		if (mainFile == null) {
			throw invalid(folder, MAIN_FILE + " is missing");
		}
		Matcher parts = split(folder, mainFile);
		Map<?, ?> header = header(folder, parts.group(1));
		Map<?, ?> metadata = (header.get("metadata") instanceof Map<?, ?> map) ? map : Map.of();
		String name = text(header, "name");
		if (name.length() > 64 || !NAME.matcher(name).matches() || !name.equals(folder)) {
			throw invalid(folder, "the name must have 1 to 64 lower-case letters, digits and single hyphens and equal "
					+ "the folder name");
		}
		String description = text(header, "description");
		if (description.isEmpty() || description.length() > 1024) {
			throw invalid(folder, "the description must have 1 to 1024 characters");
		}
		String version = text(metadata, "version");
		if (version.isEmpty()) {
			throw invalid(folder, "metadata.version is missing");
		}
		String owner = text(metadata, "owner");
		String scope = text(metadata, "scope");
		if (owner.isEmpty() || scope.isEmpty()) {
			throw invalid(folder, "metadata.owner or metadata.scope is missing");
		}
		if (!files.containsKey(CHANGES)) {
			throw invalid(folder, CHANGES + " is missing");
		}
		String tools = text(metadata, "required-tools");
		List<String> requiredTools = tools.isEmpty() ? List.of() : List.of(tools.split("\\s+"));
		for (String tool : requiredTools) {
			if (!KNOWN_TOOLS.contains(tool)) {
				throw invalid(folder, "unknown tool " + tool);
			}
		}
		Text text = new Text(parts.group(2));
		if (text.content().isBlank() || text.lines() >= MAX_LINES) {
			throw invalid(folder, "the text must not be empty and must have fewer than " + MAX_LINES + " lines");
		}
		LINK.matcher(text.content()).results().map(link -> link.group(1)).forEach(link -> {
			if (!files.containsKey(link)) {
				throw invalid(folder, "the linked file " + link + " is missing");
			}
		});
		return new Skill(name, description, version, owner, scope, requiredTools);
	}

	private static Matcher split(String folder, Resource file) {
		Matcher parts = FILE.matcher(read(file));
		if (!parts.matches()) {
			throw invalid(folder, MAIN_FILE + " must start with a header between two lines of ---");
		}
		return parts;
	}

	private static Map<?, ?> header(String folder, String yaml) {
		try {
			return (new Yaml(new SafeConstructor(new LoaderOptions())).load(yaml) instanceof Map<?, ?> map) ? map
					: Map.of();
		}
		catch (YAMLException ex) {
			throw invalid(folder, "the header is not valid YAML");
		}
	}

	private static String text(Map<?, ?> values, String key) {
		return (values.get(key) != null) ? values.get(key).toString().strip() : "";
	}

	private static String read(Resource file) {
		try {
			return file.getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n");
		}
		catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}

	private static IllegalStateException invalid(String folder, String problem) {
		return new IllegalStateException("Skill " + folder + ": " + problem);
	}

	/** Names, descriptions and versions only. */
	public List<Skill> all() {
		return entries.values().stream().map(Entry::skill).toList();
	}

	public Optional<Skill> find(String name) {
		return Optional.ofNullable(entries.get(name)).map(Entry::skill);
	}

	Text mainText(Skill skill) {
		return new Text(split(skill.name(), entries.get(skill.name()).files().get(MAIN_FILE)).group(2));
	}

	/** The extra files that the main text links to, in its order. */
	List<String> linkedFiles(Skill skill) {
		return LINK.matcher(mainText(skill).content()).results().map(link -> link.group(1)).distinct().toList();
	}

	/** Empty unless the file belongs to the Skill. No path is built from {@code file}. */
	Optional<Text> file(Skill skill, String file) {
		return Optional.ofNullable(entries.get(skill.name()).files().get(file))
			.filter(resource -> !file.equals(MAIN_FILE) && !file.equals(CHANGES))
			.map(resource -> new Text(read(resource)));
	}

}
