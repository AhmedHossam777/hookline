package dev.hookline.delivery;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("vault-lab")
class VaultDeliveryIT {
	@Autowired JdbcTemplate db;
	@Autowired AttemptRepository attempts;

	@Test
	void vaultCredentialsConnectToTheDeliveryLab() {
		assertEquals("hookline_vault", db.queryForObject("select current_database()", String.class));
		assertEquals("del_vault_lab", db.queryForObject("select current_user", String.class));
		assertEquals(Boolean.FALSE, db.queryForObject(
				"select rolsuper from pg_roles where rolname = current_user", Boolean.class));
		assertTrue(attempts.history("vault-probe").isEmpty());
	}
}
