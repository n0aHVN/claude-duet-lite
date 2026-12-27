package com.claudeduet.api;

import java.util.List;

import com.claudeduet.llm.ModelClient;
import com.claudeduet.support.FakeGoogle;
import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

/** Ctrl+C lets a running request finish, but the app takes no new connections, also not its own ones to the tools. */
@DirtiesContext
class ResumeAfterStopTests extends IntegrationTest {

	private static final String ROUTE = """
			{"relation":"NEW","vague_reference":false,"refers_to":[],"details":[],"present_state":false,"source_clear":true,"intent":"LOOKUP",
			"required_capabilities":["gmail"],"subtasks":[],"known_workflow":"none","requires_dynamic_execution":false,
			"separate_requests":1,"question":"none","recommended_pattern":"DIRECT_TOOL","confidence":0.95}""";

	@Autowired
	private ServletWebServerApplicationContext context;

	@MockitoSpyBean
	private ModelClient client;

	@Test
	void aRunStaysOpenWhenTheAppIsStoppedBeforeARead() {
		doAnswer(call -> {
			if (count("run_step") == 1) {
				context.publishEvent(new ContextClosedEvent(context));
				context.getWebServer().shutDownGracefully(result -> {
				});
			}
			return call.callRealMethod();
		}).when(client).complete(any(ModelClient.Request.class));
		browser.signIn(FakeGoogle.ANNA);
		google.addMessage("m1", "Shop <shop@example.com>", "Welcome", List.of("INBOX"),
				FakeGoogle.part("text/plain", "Hello"));
		model.answer(ROUTE, """
				{"keywords":"none","sender":"shop","mailbox":"received","from":"none","to":"none","unread_only":false,"max_results":1}""");

		var response = browser.postJson("/api/runs", "{\"request\":\"What is in the email from the shop?\"}");

		assertThat(jdbc.queryForList("SELECT coalesce(stop_reason, 'open') FROM run", String.class)).containsExactly("open");
		assertThat(response.statusCode()).isEqualTo(503);
		assertThat(jdbc.queryForList("SELECT step_key FROM run_step ORDER BY created_at", String.class))
			.containsExactly("request-analysis-1", "lookup-arguments-1");
	}

}
