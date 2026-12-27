package com.claudeduet.skills;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.claudeduet.llm.ModelException;
import com.claudeduet.observability.ModelCallRecorder;
import com.claudeduet.llm.RunBudgets;
import com.claudeduet.persistence.AppUser;
import com.claudeduet.persistence.AppUserRepository;
import com.claudeduet.persistence.Run;
import com.claudeduet.persistence.RunRepository;
import com.claudeduet.persistence.Span;
import com.claudeduet.persistence.SpanRepository;
import com.claudeduet.skills.Skill.Text;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.tuple;

class SkillSessionTests extends IntegrationTest {

	private static final String RUBRIC = "references/priority-rubric.md";

	@Autowired
	private SkillService skills;

	@Autowired
	private ModelCallRecorder recorder;

	@Autowired
	private AppUserRepository users;

	@Autowired
	private RunRepository runs;

	@Autowired
	private SpanRepository spans;

	private UUID runId;

	@BeforeEach
	void createRun() {
		model.skill = null;
		AppUser user = users.save(new AppUser("a", "anna@example.com"));
		runId = runs.save(new Run(user.getId(), "Secret request")).getId();
	}

	private SkillSession start() {
		return skills.start(runId, recorder.forRun(runId));
	}

	private List<Span> records() {
		return spans.findByRunIdOrderByCreatedAt(runId);
	}

	@Test
	void recordsAllFourStepsInOrder() {
		SkillSession session = start();
		session.selectForWorkflow("daily-brief", "morning-brief");
		Text main = session.load();
		Text rubric = session.read(RUBRIC).orElseThrow();

		assertThat(main.content()).contains("## Steps");
		assertThat(model.requests).isEmpty();
		assertThat(jdbc.queryForList("SELECT DISTINCT type FROM span", String.class)).containsExactly("SKILL");
		assertThat(records()).extracting(Span::getName, Span::getOutcome, Span::getSanitizedArgs)
			.containsExactly(
					tuple("catalog", "DISCOVERED",
							Map.of("skills", List.of(Map.of("name", "meeting-investigation", "version", "2"),
									Map.of("name", "morning-brief", "version", "2")))),
					tuple("morning-brief", "SELECTED", Map.of("selected_by", "WORKFLOW", "workflow", "daily-brief")),
					tuple("morning-brief", "LOADED",
							Map.of("version", "2", "lines", main.lines(), "characters", main.content().length())),
					tuple("morning-brief", "RESOURCE_READ", Map.of("file", RUBRIC, "lines", rubric.lines(),
							"characters", rubric.content().length())));
	}

	@Test
	void loadsNothingWhenNoSkillIsNeeded() {
		model.answer("{\"skill\":\"none\"}");
		SkillSession session = start();

		assertThat(session.selectForRequest("Secret question", RunBudgets.defaults())).isEmpty();

		assertThatIllegalStateException().isThrownBy(session::load);
		assertThatIllegalStateException().isThrownBy(() -> session.read(RUBRIC));
		assertThat(records()).extracting(Span::getName, Span::getOutcome)
			.containsExactly(tuple("catalog", "DISCOVERED"), tuple("skill-selection", "VALID"),
					tuple("none", "SELECTED"));
		assertThat(records().getLast().getSanitizedArgs()).isEqualTo(Map.of("selected_by", "MODEL"));
	}

	@Test
	void letsTheModelSelectASkill() {
		model.answer("{\"skill\":\"morning-brief\"}");
		SkillSession session = start();

		assertThat(session.selectForRequest("Secret question", RunBudgets.defaults()).orElseThrow().name()).isEqualTo("morning-brief");
		assertThat(session.load().content()).isNotBlank();
	}

	@Test
	void selectsNothingAfterTwoInvalidChoices() {
		model.answer("{\"skill\":\"send-email\"}", "{\"skill\":\"send-email\"}");
		SkillSession session = start();

		assertThatExceptionOfType(InvalidSkillChoiceException.class)
			.isThrownBy(() -> session.selectForRequest("Secret question", RunBudgets.defaults()));

		assertThatIllegalStateException().isThrownBy(session::load);
		assertThat(records()).extracting(Span::getOutcome, Span::getErrorCode)
			.containsExactly(tuple("DISCOVERED", null), tuple("INVALID", "RULES"), tuple("INVALID", "RULES"));
	}

	@Test
	void selectsNothingWhenTheModelFails() {
		model.status = 401;
		SkillSession session = start();

		assertThatExceptionOfType(ModelException.class)
			.isThrownBy(() -> session.selectForRequest("Secret question", RunBudgets.defaults()));

		assertThatIllegalStateException().isThrownBy(session::load);
		assertThat(records().getLast().getOutcome()).isEqualTo("FAILED");
	}

	@Test
	void refusesAFileOfAnotherPlaceAndRecordsIt() {
		SkillSession session = start();
		session.selectForWorkflow("daily-brief", "morning-brief");
		session.load();

		assertThat(session.read("../../application.properties")).isEmpty();

		Span refusal = records().getLast();
		assertThat(refusal.getOutcome()).isEqualTo("REFUSED");
		assertThat(refusal.getErrorCode()).isEqualTo("UNKNOWN_FILE");
		assertThat(refusal.getSanitizedArgs()).isEmpty();
	}

	@Test
	void refusesStepsInTheWrongOrder() {
		SkillSession session = start();
		assertThatIllegalStateException().isThrownBy(session::load);
		assertThatIllegalStateException().isThrownBy(() -> session.read(RUBRIC));
		assertThatIllegalArgumentException().isThrownBy(() -> session.selectForWorkflow("daily-brief", "other"));

		session.selectForWorkflow("daily-brief", "morning-brief");
		assertThatIllegalStateException().isThrownBy(() -> session.read(RUBRIC));
		assertThatIllegalStateException()
			.isThrownBy(() -> session.selectForWorkflow("daily-brief", "morning-brief"));
		assertThatIllegalStateException().isThrownBy(() -> session.selectForRequest("Secret question", RunBudgets.defaults()));

		assertThat(records()).extracting(Span::getOutcome).containsExactly("DISCOVERED", "SELECTED");
	}

	@Test
	void recordsNoTextAndNoPermission() {
		model.answer("{\"skill\":\"morning-brief\"}");
		SkillSession session = start();
		session.selectForRequest("Secret question", RunBudgets.defaults());
		session.load();
		session.read(RUBRIC);
		session.read("Secret file");

		assertThat(records()).extracting(Span::getDecision).containsOnlyNulls();
		assertThat(jdbc.queryForList("SELECT span::text FROM span", String.class))
			.noneMatch(row -> row.contains("Secret") || row.contains("required-tools") || row.contains("## "));
	}

}
