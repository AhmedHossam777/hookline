package dev.hookline.subscription;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequiredArgsConstructor
class SubscriptionReads {
	record Lookup(List<String> ids) {}
	record Current(String id, boolean active, String url) {}

	private final SubscriptionRepository subscriptions;

	@PostMapping("/internal/subscriptions/lookup")
	List<Current> lookup(@RequestBody Lookup request) {
		if (request.ids() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
		}
		if (request.ids().isEmpty()) {
			return List.of();
		}
		return subscriptions.findByIdInOrderByIdDesc(request.ids()).stream()
				.map(s -> new Current(s.getId(), s.isActive(), s.getCallbackUrl()))
				.toList();
	}
}
