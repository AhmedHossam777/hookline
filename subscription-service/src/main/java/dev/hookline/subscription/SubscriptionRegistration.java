package dev.hookline.subscription;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
public class SubscriptionRegistration {
	public record Registration(String eventType, String receiver, Boolean active) {}

	private final SubscriptionRepository subscriptions;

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

		String url = "http://127.0.0.1:8081/hooks/" + input.receiver();
		int changed = subscriptions.upsert(id, input.eventType(), url, input.active());
		if (changed == 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
							"A subscription cannot change event type");
		}
	}
}
