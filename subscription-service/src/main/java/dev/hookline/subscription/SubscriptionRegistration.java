package dev.hookline.subscription;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class SubscriptionRegistration {
	public record Registration(String eventType, String receiver, Boolean active) {}

	private final JdbcTemplate db;

	public SubscriptionRegistration(JdbcTemplate db) {
		this.db = db;
	}

	@PutMapping("/subscriptions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void register(@PathVariable("id") String id,
	                     @RequestBody Registration input) {
		if (id.isBlank() || input.eventType() == null || input.eventType().isBlank()
						|| input.active() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"id, eventType and active are required");
		}
		if (!"warehouse".equals(input.receiver())
						&& !"accounting".equals(input.receiver())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"Unknown receiver");
		}

		String url = "<http://127.0.0.1:8081/hooks/>" + input.receiver();
		int changed = db.update("""
                INSERT INTO subscriptions.targets AS existing
                    (id, event_type, callback_url, active)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (id) DO UPDATE
                SET callback_url = EXCLUDED.callback_url,
                    active = EXCLUDED.active
                WHERE existing.event_type = EXCLUDED.event_type
                """, id, input.eventType(), url, input.active());

		if (changed == 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
							"A subscription cannot change event type");
		}
	}
}