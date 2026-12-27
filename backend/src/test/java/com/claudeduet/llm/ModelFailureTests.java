package com.claudeduet.llm;

import java.util.List;
import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.FakeModel;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** Whole runs while the model has problems, with the pause switched on. Each test leaves the model working. */
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = { "app.llm.pause-after=5", "app.llm.pause=3s" })
class ModelFailureTests extends IntegrationTest {

	/** A request that ends after one call of the model. */
	private static final String DECLINED = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,"intent":"NOT_SUPPORTED","required_capabilities":[],"subtasks":[],
			"known_workflow":"none","requires_dynamic_execution":false,"separate_requests":1,"question":"none",
			"recommended_pattern":"DENY","confidence":0.91}""";

	@BeforeEach
	void signIn() {
		browser.signIn(FakeGoogle.ANNA);
	}

	private JsonNode start(String request) {
		var response = browser.postJson("/api/runs",
				JsonMapper.shared().writeValueAsString(Map.of("request", request)));
		assertThat(response.statusCode()).isEqualTo(200);
		return JsonMapper.shared().readTree(response.body());
	}

	private List<String> tries() {
		return jdbc.queryForList("SELECT sanitized_args::jsonb ->> 'try' FROM span ORDER BY created_at", String.class);
	}

	@Test
	void theUserDoesNotNoticeAShortProblem() {
		model.failFirst(429, 429);
		model.answer(DECLINED);

		JsonNode run = start("Delete that email");

		assertThat(run.at("/route/selectedPattern").asString()).isEqualTo("DENY");
		assertThat(model.requests).hasSize(3);
		assertThat(tries()).containsExactly("1", "2", "3");
		assertThat(jdbc.queryForList("SELECT outcome FROM span ORDER BY created_at", String.class))
			.containsExactly("FAILED", "FAILED", "VALID");
	}

	@Test
	void aBrokenModelIsLeftAloneAndUsedAgainLater(CapturedOutput output) throws InterruptedException {
		model.status = 503;

		JsonNode first = start("Zebra secret request");
		assertThat(first.path("stopReason").asString()).isEqualTo("MODEL_FAILED");
		assertThat(tries()).containsExactly("1", "2", "3", "4");

		JsonNode second = start("Zebra secret request");
		assertThat(second.path("reply").asString()).contains("paused");
		assertThat(model.requests).as("the fifth failure starts the pause").hasSize(5);

		JsonNode third = start("Zebra secret request");
		assertThat(third.path("status").asString()).isEqualTo("FAILED");
		assertThat(third.path("reply").asString()).contains("paused");
		assertThat(model.requests).hasSize(5);

		assertThat(output.getAll()).doesNotContain("Zebra", FakeModel.KEY);
		assertThat(jdbc.queryForList("SELECT sanitized_args FROM span", String.class))
			.noneMatch(details -> details.contains("Zebra") || details.contains(FakeModel.KEY));

		Thread.sleep(3100);
		model.status = 200;
		model.answer(DECLINED);
		assertThat(start("Delete that email").at("/route/selectedPattern").asString()).isEqualTo("DENY");
		assertThat(model.requests).hasSize(6);
	}

}
