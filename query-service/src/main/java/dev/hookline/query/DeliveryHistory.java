package dev.hookline.query;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

record Attempt(String subscriptionId, int attemptNo, String sentTo, int statusCode) {}

@Component
public class DeliveryHistory {
	private final DeliveryApi api;

	public DeliveryHistory(DeliveryApi api) {
		this.api = api;
	}

	public List<Attempt> forEvent(String eventId) {
		var response = api.attempts(eventId);
		var type = response.getHeaders().getContentType();
		JsonNode body = response.getBody();
		if (response.getStatusCode().value() != 200
				|| type == null || !MediaType.APPLICATION_JSON.includes(type)
				|| body == null || !body.isArray()) {
			throw new RestClientException("Expected HTTP 200 and a JSON array of attempts");
		}

		var rows = new ArrayList<Attempt>();
		for (JsonNode row : body) {
			rows.add(new Attempt(
					text(row, "subscriptionId"),
					number(row, "attemptNo", 1, Integer.MAX_VALUE),
					text(row, "sentTo"),
					number(row, "statusCode", 100, 599)));
		}
		return List.copyOf(rows);
	}

	private static String text(JsonNode row, String field) {
		JsonNode value = row.path(field);
		if (!value.isString() || value.asString().isBlank()) {
			throw new RestClientException("Missing or invalid " + field);
		}
		return value.asString();
	}

	private static int number(JsonNode row, String field, int min, int max) {
		JsonNode value = row.path(field);
		if (!value.isIntegralNumber() || !value.canConvertToInt()
				|| value.intValue() < min || value.intValue() > max) {
			throw new RestClientException("Missing or invalid " + field);
		}
		return value.intValue();
	}
}
