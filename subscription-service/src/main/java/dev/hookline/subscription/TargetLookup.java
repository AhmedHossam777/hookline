package dev.hookline.subscription;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class TargetLookup {
	public record Target(String subscriptionId, String targetUrl) {}

	private final SubscriptionRepository subscriptions;

	@GetMapping("/internal/targets")
	public List<Target> find(@RequestParam("type") String type) {
		if (type.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"type must have a value");
		}
		return subscriptions.findByEventTypeAndActiveTrueOrderByIdAsc(type).stream()
				.map(s -> new Target(s.getId(), s.getCallbackUrl()))
				.toList();
	}
}
