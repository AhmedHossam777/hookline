package dev.hookline.subscription;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class TargetLookup {
	public record Target(String subscriptionId, String targetUrl) {}

	private final JdbcTemplate db;

	public TargetLookup(JdbcTemplate db) {
		this.db = db;
	}

	@GetMapping("/internal/targets")
	public List<Target> find(@RequestParam("type") String type) {
		if (type.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"type must have a value");
		}
		return db.query("""
                SELECT id, callback_url
                FROM subscriptions.targets
                WHERE event_type = ? AND active
                ORDER BY id
                """, (rs, rowNum) -> new Target(
						rs.getString("id"), rs.getString("callback_url")), type);
	}
}