package dev.hookline.subscription;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
class SubscriptionReads {
	record Lookup(List<String> ids) {}
	record Current(String id, boolean active, String url) {}

	private final NamedParameterJdbcTemplate db;

	SubscriptionReads(NamedParameterJdbcTemplate db) {
		this.db = db;
	}

	@PostMapping("/internal/subscriptions/lookup")
	List<Current> lookup(@RequestBody Lookup request) {
		if (request.ids() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		if (request.ids().isEmpty()) {
			return List.of();
		}
		return db.query("""
                SELECT id, active, callback_url
                FROM subscriptions.targets
                WHERE id IN (:ids)
                ORDER BY id DESC
                """, Map.of("ids", request.ids()),
						(rs, row) -> new Current(rs.getString(1), rs.getBoolean(2), rs.getString(3)));
	}
}