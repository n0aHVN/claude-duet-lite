package com.claudeduet.routing;

import com.claudeduet.routing.WorkflowRegistry.Workflow;
import com.claudeduet.skills.Skill;
import com.claudeduet.skills.SkillLibrary;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowRegistryTests {

	@Test
	void everyNamedSkillExistsAndFitsTheWorkflow() {
		SkillLibrary library = new SkillLibrary();

		for (Workflow workflow : new WorkflowRegistry().all()) {
			Skill skill = library.find(workflow.skill()).orElseThrow();
			assertThat(skill.requiredTools())
				.allSatisfy(tool -> assertThat(workflow.capabilities()).anyMatch(able -> tool.startsWith(able.id())));
		}
	}

	@Test
	void theDailyBriefUsesTheMorningBriefSkill() {
		assertThat(new WorkflowRegistry().find("daily-brief").orElseThrow().skill()).isEqualTo("morning-brief");
	}

}
