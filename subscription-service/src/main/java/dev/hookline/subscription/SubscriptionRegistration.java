package dev.hookline.subscription;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class SubscriptionRegistration {
	public record Registration(String eventType, String receiver, Boolean active) {}

	private final SubscriptionRepository subscriptions;
	private final String receiverUrl;

	public SubscriptionRegistration(SubscriptionRepository subscriptions,
	                                @Value("${hookline.receiver-url}") String receiverUrl) {
		this.subscriptions = subscriptions;
		this.receiverUrl = receiverUrl;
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

		String url = receiverUrl + "/hooks/" + input.receiver();
		int changed = subscriptions.upsert(id, input.eventType(), url, input.active());
		if (changed == 0) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
							"A subscription cannot change event type");
		}
	}
}
