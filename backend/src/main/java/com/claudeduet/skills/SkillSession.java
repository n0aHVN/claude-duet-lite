package com.claudeduet.skills;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.SpanRepository;
import com.claudeduet.skills.Skill.Text;
import com.claudeduet.skills.SkillSelector.Choice;

/**
 * The Skill of one run, in fixed steps: found, selected, loaded, file read. Each step is recorded without its text.
 * It only gives out text; no step changes a permission.
 */
public class SkillSession {

	static final String TYPE = "SKILL";

	private final UUID runId;

	private final SkillLibrary library;

	private final SkillSelector selector;

	private final SpanRepository spans;

	private final ModelCallListener listener;

	private boolean chosen;

	/** Null until a Skill is selected, and when none is needed. */
	private Skill selected;

	private boolean loaded;

	SkillSession(UUID runId, SkillLibrary library, SkillSelector selector, SpanRepository spans,
			ModelCallListener listener) {
		this.runId = runId;
		this.library = library;
		this.selector = selector;
		this.spans = spans;
		this.listener = listener;
		List<Map<String, String>> found = library.all()
			.stream()
			.map(skill -> Map.of("name", skill.name(), "version", skill.version()))
			.toList();
		record("catalog", "DISCOVERED", null, Map.of("skills", found));
	}

	/** Selects the Skill that a registered workflow names. Needs no model call. */
	public Skill selectForWorkflow(String workflow, String skillName) {
		requireNotChosen();
		Skill skill = library.find(skillName)
			.orElseThrow(() -> new IllegalArgumentException("Workflow " + workflow + " names an unknown Skill"));
		select(skill, Map.of("selected_by", "WORKFLOW", "workflow", workflow));
		return skill;
	}

	/**
	 * Lets the model select a Skill for the request, or none.
	 * @throws InvalidSkillChoiceException if the answer and its correction were invalid
	 * @throws com.claudeduet.llm.ModelException if the model gave no usable answer
	 */
	public Optional<Skill> selectForRequest(String request, RunBudget budget) {
		requireNotChosen();
		Choice choice = selector.select(request, listener, budget).value();
		if (choice == null) {
			throw new InvalidSkillChoiceException();
		}
		select(library.find(choice.skill()).orElse(null), Map.of("selected_by", "MODEL"));
		return Optional.ofNullable(selected);
	}

	/** The procedure of the selected Skill. */
	public Text load() {
		if (selected == null) {
			throw new IllegalStateException("No Skill is selected");
		}
		Text text = library.mainText(selected);
		loaded = true;
		record(selected.name(), "LOADED", null, Map.of("version", selected.version(), "lines", text.lines(),
				"characters", text.content().length()));
		return text;
	}

	/** The extra files that the selected Skill links to. */
	public List<String> linkedFiles() {
		return library.linkedFiles(selected);
	}

	/** An extra file of the loaded Skill. Empty if the file does not belong to it. */
	public Optional<Text> read(String file) {
		if (!loaded) {
			throw new IllegalStateException("No Skill is loaded");
		}
		Optional<Text> text = library.file(selected, file);
		if (text.isPresent()) {
			record(selected.name(), "RESOURCE_READ", null, Map.of("file", file, "lines", text.get().lines(),
					"characters", text.get().content().length()));
		}
		else {
			// The wanted name can be model text, so it is not recorded.
			record(selected.name(), "REFUSED", "UNKNOWN_FILE", Map.of());
		}
		return text;
	}

	private void requireNotChosen() {
		if (chosen) {
			throw new IllegalStateException("The Skill of this run is already chosen");
		}
	}

	private void select(Skill skill, Map<String, Object> details) {
		chosen = true;
		selected = skill;
		record((skill != null) ? skill.name() : SkillSelector.NONE, "SELECTED", null, details);
	}

	private void record(String name, String outcome, String errorCode, Map<String, Object> details) {
		spans.save(new Span(runId, TYPE, name, details, null, outcome, errorCode, 0));
	}

}
