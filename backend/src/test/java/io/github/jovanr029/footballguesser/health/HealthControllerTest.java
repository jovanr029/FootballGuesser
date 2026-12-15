package io.github.jovanr029.footballguesser.health;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import io.github.jovanr029.footballguesser.TestcontainersConfiguration;

/**
 * Integration test: the full Spring context (security included) against a real Postgres that
 * Testcontainers starts in Docker. MockMvc sends requests through Spring MVC without opening a port.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HealthControllerTest {

	@Autowired
	MockMvcTester mvc;

	@Test
	void apiHealthIsPublicAndReportsTheDatabase() {
		assertThat(mvc.get().uri("/api/health"))
			.hasStatusOk()
			.bodyJson()
			.satisfies(json -> {
				json.assertThat().extractingPath("$.status").isEqualTo("UP");
				json.assertThat().extractingPath("$.database").asString().startsWith("PostgreSQL 18");
			});
	}

	@Test
	void actuatorHealthIsPublic() {
		assertThat(mvc.get().uri("/actuator/health"))
			.hasStatusOk()
			.bodyJson()
			.extractingPath("$.status")
			.isEqualTo("UP");
	}

	@Test
	void everythingElseNeedsALogin() {
		assertThat(mvc.get().uri("/api/predictions")).hasStatus(HttpStatus.UNAUTHORIZED);
	}

}
