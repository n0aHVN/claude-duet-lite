package com.claudeduet.api;

import java.util.Map;

import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

/** A run that has less time than one model call can take. */
@TestPropertySource(properties = "app.llm.run-limit=1s")
class RunTimeLimitTests extends IntegrationTest {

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

	@Test
	void stopsWithoutAskingTheModel() {
		JsonNode run = start("Prepare my daily brief");

		assertThat(run.path("status").asString()).isEqualTo("LIMIT_REACHED");
		assertThat(run.path("stopReason").asString()).isEqualTo("OUT_OF_TIME");
		assertThat(run.path("reply").asString()).contains("too long");
		assertThat(model.requests).isEmpty();
	}

}
