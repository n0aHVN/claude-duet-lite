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

/** The whole application on a random port, with a real database and a fake Google. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

	protected static final FakeGoogle google = new FakeGoogle();

	@LocalServerPort
	protected int port;

	@Autowired
	protected JdbcTemplate jdbc;

	protected TestBrowser browser;

	@DynamicPropertySource
	static void googleProperties(DynamicPropertyRegistry registry) {
		google.properties().forEach((name, value) -> registry.add(name, () -> value));
	}

	@BeforeEach
	void startClean() {
		jdbc.execute("TRUNCATE app_user, oauth_credential, run, span, spring_session, spring_session_attributes");
		google.reset();
		browser = new TestBrowser(port, google);
	}

	protected int count(String table) {
		return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
	}

}
