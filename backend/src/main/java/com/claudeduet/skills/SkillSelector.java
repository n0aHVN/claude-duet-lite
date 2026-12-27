package com.claudeduet.skills;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.claudeduet.llm.CheckedCall;
import com.claudeduet.llm.CheckedCall.Outcome;
import com.claudeduet.llm.ModelCallListener;
import com.claudeduet.llm.ModelClient;
import com.claudeduet.llm.OutputValidator;
import com.claudeduet.llm.PromptTemplate;
import com.claudeduet.llm.RunBudget;
import com.claudeduet.llm.RunBudgets;
import org.springframework.stereotype.Component;

/** Lets the model choose a Skill by name and description. Code accepts only a Skill that exists, or none. */
@Component
public class SkillSelector {

	public static final String NONE = "none";

	/** The model's answer: the name of a Skill, or {@link #NONE}. */
	public record Choice(String skill) {
	}

	private final PromptTemplate template = PromptTemplate.load("skill-selection", "v1");

	private final CheckedCall<Choice> call;

	private final SkillLibrary library;

	public SkillSelector(ModelClient model, SkillLibrary library) {
		this.call = new CheckedCall<>(model, template, new OutputValidator<>(template.schema(), Choice.class));
		this.library = library;
	}

	/** For a choice that belongs to no run. */
	public Outcome<Choice> select(String request, ModelCallListener listener) {
		return select(request, listener, RunBudgets.defaults());
	}

	public Outcome<Choice> select(String request, ModelCallListener listener, RunBudget budget) {
		String skills = library.all()
			.stream()
			.map(skill -> "- " + skill.name() + ": " + skill.description())
			.collect(Collectors.joining("\n"));
		return call.run(Map.of("skills", skills, "request", request), this::check, listener, budget);
	}

	public PromptTemplate template() {
		return template;
	}

	private List<String> check(Choice choice) {
		boolean known = choice.skill().equals(NONE) || library.find(choice.skill()).isPresent();
		return known ? List.of() : List.of("skill must be the name of a listed skill or none");
	}

}
