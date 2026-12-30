package com.claudeduet.routing;

import com.claudeduet.routing.WorkflowRegistry.Workflow;
import com.claudeduet.skills.Skill;
import com.claudeduet.skills.SkillLibrary;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class WorkflowRegistryTests {

	@Test
	void everyNamedSkillExistsAndFitsTheWorkflow() {
		SkillLibrary library = new SkillLibrary();

		for (Workflow workflow : new WorkflowRegistry().all()) {
			if (Set.of(WorkflowRegistry.EMAIL_REPLY, WorkflowRegistry.NEW_EMAIL, WorkflowRegistry.EMAIL_EVENT, WorkflowRegistry.OWN_EVENT).contains(workflow.name())) {
				assertThat(workflow.skill()).isNull();
				continue;
			}
			Skill skill = library.find(workflow.skill()).orElseThrow();
			assertThat(workflow.capabilities())
				.allSatisfy(able -> assertThat(skill.requiredTools()).anyMatch(tool -> tool.startsWith(able.id())));
		}
	}

	@Test
	void aNewEmailReadsNothing() {
		assertThat(new WorkflowRegistry().find(WorkflowRegistry.NEW_EMAIL).orElseThrow().capabilities()).isEmpty();
	}

	@Test
	void theDailyBriefHasEveryToolOfItsSkill() {
		Workflow brief = new WorkflowRegistry().find("daily-brief").orElseThrow();

		assertThat(new SkillLibrary().find(brief.skill()).orElseThrow().requiredTools())
			.allSatisfy(tool -> assertThat(brief.capabilities()).anyMatch(able -> tool.startsWith(able.id())));
	}

	@Test
	void theDailyBriefUsesTheMorningBriefSkill() {
		assertThat(new WorkflowRegistry().find("daily-brief").orElseThrow().skill()).isEqualTo("morning-brief");
	}

}
