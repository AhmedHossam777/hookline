package dev.hookline.delivery;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeliveryMigrationTest {
	private static final String V1_INSERT = """
            INSERT INTO delivery.attempts
                (event_id, subscription_id, attempt_no, target_url, status_code)
            VALUES (?, 'sub-7', 1, '<https://old.example/paid>', 503)
            """;

	@Test
	void upgradesExistingReceiptsAndStillAcceptsTheOldInsert() {
		try (var postgres = new PostgreSQLContainer("postgres:17")) {
			postgres.start();
			var db = new DriverManagerDataSource(
							postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
			var sql = new JdbcTemplate(db);
			sql.execute("CREATE SCHEMA delivery");

			assertEquals(1, through(db, "1").migrate().migrationsExecuted);
			sql.update(V1_INSERT, "before");

			var v2 = through(db, "2");
			assertEquals(1, v2.migrate().migrationsExecuted, "Expected one upgrade to V2");
			assertEquals(1, sql.queryForObject("""
                    SELECT count(*) FROM delivery.attempts
                    WHERE event_id = 'before' AND subscription_id = 'sub-7'
                      AND attempt_no = 1 AND status_code = 503
                      AND target_url = '<https://old.example/paid>'
                      AND recorded_at IS NULL
                    """, Integer.class));

			sql.update(V1_INSERT, "after");
			assertEquals(1, sql.queryForObject("""
                    SELECT count(*) FROM delivery.attempts
                    WHERE event_id = 'after' AND recorded_at IS NOT NULL
                    """, Integer.class));

			v2.validate();
			assertEquals(0, v2.migrate().migrationsExecuted);
			assertEquals(2, sql.queryForObject(
							"SELECT count(*) FROM delivery.attempts", Integer.class));
		}
	}

	private static Flyway through(DriverManagerDataSource db, String version) {
		return Flyway.configure()
		             .dataSource(db)
		             .schemas("delivery")
		             .defaultSchema("delivery")
		             .createSchemas(false)
		             .target(version)
		             .load();
	}
}