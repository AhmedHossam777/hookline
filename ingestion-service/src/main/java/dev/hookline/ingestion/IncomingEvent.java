package dev.hookline.ingestion;

import tools.jackson.databind.JsonNode;

public record IncomingEvent(String id, String eventType, JsonNode payload) {
	public boolean valid() {
		return id != null && !id.isBlank()
						&& eventType != null && !eventType.isBlank()
						&& payload != null && payload.isObject();
	}
}