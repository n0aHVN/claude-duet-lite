package com.claudeduet.skills;

/** The model named an unknown Skill twice, so none was selected. */
public class InvalidSkillChoiceException extends RuntimeException {

	InvalidSkillChoiceException() {
		super("The model did not name an existing Skill");
	}

}
