package io.github.jovanr029.footballguesser.health;

import java.time.Instant;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/health: proves the whole chain works (browser → Vite proxy → Spring → Postgres).
 * Actuator's /actuator/health is the one hosting platforms should poll; this one is for the UI.
 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

	private final JdbcTemplate jdbcTemplate;

	// Constructor injection: Spring sees this constructor, finds the JdbcTemplate bean it
	// auto-configured from spring.datasource.*, and passes it in. No @Autowired needed.
	public HealthController(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	@GetMapping
	public HealthResponse health() {
		String database;
		try {
			database = jdbcTemplate.queryForObject("select current_setting('server_version')", String.class);
		}
		catch (DataAccessException ex) {
			return new HealthResponse("DOWN", null, Instant.now());
		}
		return new HealthResponse("UP", "PostgreSQL " + database, Instant.now());
	}

	/** A record is serialised to JSON by Jackson: {"status":"UP","database":"PostgreSQL 18.1","time":"..."}. */
	public record HealthResponse(String status, String database, Instant time) {
	}

}
