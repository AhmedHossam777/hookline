package dev.hookline.delivery;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.util.List;

@Service
public class DeliveryService {
	// this is what the Ingestion send
	public record Command(String eventId, String eventType, JsonNode payload,
	                      String subscriptionId, String targetUrl) {}

	// Ingestion reads it.
	public record Receipt(String subscriptionId, int statusCode) {}

	public record HistoryItem(String subscriptionId, int attemptNo,
	                          String sentTo, int statusCode) {}

	private final WebhookClient webhooks;
	private final AttemptRepository attempts;

	public DeliveryService(WebhookClient webhooks, AttemptRepository attempts) {
		this.webhooks = webhooks;
		this.attempts = attempts;
	}

	public Receipt deliver(Command command) {
		if (blank(command.eventId()) || blank(command.eventType())
						|| blank(command.subscriptionId()) || command.payload() == null
						|| !command.payload().isObject()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid command");
		}

		var id = new AttemptId(command.eventId(), command.subscriptionId(), 1);
		if (attempts.existsById(id)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Receipt already exists");
		}

		int status;
		try {
			status = webhooks.send(command.targetUrl(), command.eventId(),
							command.eventType(), command.payload());
		} catch (RestClientException ex) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
							"No confirmed receiver response", ex);
		}

		attempts.save(new DeliveryAttempt(id, command.targetUrl(), status));
		return new Receipt(command.subscriptionId(), status);
	}

	public List<HistoryItem> history(String eventId) {
		if (blank(eventId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing eventId");
		}
		return attempts.history(eventId).stream()
		               .map(a -> new HistoryItem(a.getId().subscriptionId(),
						               a.getId().attemptNo(), a.getTargetUrl(), a.getStatusCode()))
		               .toList();
	}

	private static boolean blank(String value) {
		return value == null || value.isBlank();
	}
}