package dev.hookline.subscription;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionMigrationTests {
	@Test
	void repairsOnlyCallbacksWrittenByTheOriginalRegistrationCode() {
		try (var postgres = new PostgreSQLContainer("postgres:17")) {
			postgres.start();
			var db = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
			Flyway.configure().dataSource(db).defaultSchema("subscriptions").target("1").load().migrate();
			var sql = new JdbcTemplate(db);
			sql.update("""
					INSERT INTO subscriptions.targets (id, event_type, callback_url, active) VALUES
					('a', 'paid', '<http://127.0.0.1:8081/hooks/>warehouse', true),
					('b', 'paid', '<http://127.0.0.1:8081/hooks/>accounting', false),
					('c', 'paid', 'http://127.0.0.1:9081/hooks/warehouse', true)
					""");

			var flyway = Flyway.configure().dataSource(db).defaultSchema("subscriptions").load();
			flyway.migrate();
			assertThat(sql.queryForList("""
					SELECT callback_url FROM subscriptions.targets WHERE event_type = 'paid' ORDER BY id
					""", String.class)).containsExactly(
					"http://127.0.0.1:8081/hooks/warehouse",
					"http://127.0.0.1:8081/hooks/accounting",
					"http://127.0.0.1:9081/hooks/warehouse");
			assertThat(sql.queryForObject("SELECT active FROM subscriptions.targets WHERE id = 'b'", Boolean.class))
					.isFalse();
			assertThat(flyway.migrate().migrationsExecuted).isZero();
		}
	}
}
