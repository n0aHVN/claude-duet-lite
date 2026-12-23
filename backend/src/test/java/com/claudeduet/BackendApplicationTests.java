package com.claudeduet;

import com.claudeduet.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BackendApplicationTests extends IntegrationTest {

	@Test
	void healthIsPublic() {
		assertThat(browser.get("/actuator/health").statusCode()).isEqualTo(200);
	}

}
