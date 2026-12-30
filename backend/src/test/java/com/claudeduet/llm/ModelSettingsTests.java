package com.claudeduet.llm;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySourcesPropertyResolver;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.ResourcePropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/** The starting values in application.properties, without the private settings of this PC. */
class ModelSettingsTests {

	private static PropertySourcesPropertyResolver settings(Map<String, Object> environment) throws Exception {
		MutablePropertySources sources = new MutablePropertySources();
		sources.addLast(new MapPropertySource("environment", environment));
		sources.addLast(new ResourcePropertySource(new ClassPathResource("application.properties")));
		return new PropertySourcesPropertyResolver(sources);
	}

	@Test
	void startsWithHaikuForRoutingSolarForTheAgentAndTheFreeModelForTheRest() throws Exception {
		PropertySourcesPropertyResolver settings = settings(Map.of());

		assertThat(settings.getProperty("app.llm.model")).isEqualTo("nvidia/nemotron-3.5-super-vl:free");
		assertThat(settings.getProperty("app.llm.routing-model")).isEqualTo("anthropic/claude-haiku-5.5");
		assertThat(settings.getProperty("app.llm.agent-model")).isEqualTo("upstage/solar-mini-4-5");
		assertThat(settings.getProperty("app.llm.email-model")).isEmpty();
	}

	@Test
	void oneVariableChangesOneModel() throws Exception {
		PropertySourcesPropertyResolver settings = settings(Map.of("OPENROUTER_MODEL_EMAIL", "test/email:free"));

		assertThat(settings.getProperty("app.llm.email-model")).isEqualTo("test/email:free");
		assertThat(settings.getProperty("app.llm.routing-model")).isEqualTo("anthropic/claude-haiku-5.5");
	}

	/** The client finds the model by these names, so renaming a prompt must fail here. */
	@Test
	void thePromptsOfTheLookupExist() {
		for (String prompt : new String[] { "request-analysis", "skill-selection", "email-analysis", "reply-writing", "meeting-reading",
				"own-event-reading" }) {
			assertThat(PromptTemplate.load(prompt, "v1").name()).isEqualTo(prompt);
		}
	}

}
