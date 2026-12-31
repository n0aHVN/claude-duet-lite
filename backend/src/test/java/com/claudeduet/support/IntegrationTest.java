package com.claudeduet.support;

import com.claudeduet.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** The whole application on a random port, with a real database and a fake Google and a fake model. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

	protected static final FakeGoogle google = new FakeGoogle();

	protected static final FakeModel model = new FakeModel();

	@LocalServerPort
	protected int port;

	@Autowired
	protected JdbcTemplate jdbc;

	protected TestBrowser browser;

	@DynamicPropertySource
	static void fakeServices(DynamicPropertyRegistry registry) {
		google.properties().forEach((name, value) -> registry.add(name, () -> value));
		model.properties().forEach((name, value) -> registry.add(name, () -> value));
	}

	@BeforeEach
	void startClean() {
		jdbc.execute("TRUNCATE app_user, approval, outgoing_email, calendar_change, oauth_credential, email, conversation, evidence, evidence_passage, run_step, email_triage, email_watch, run, route_decision, span, spring_session, spring_session_attributes");
		google.reset();
		model.reset();
		browser = new TestBrowser(port, google);
	}

	protected int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

}
