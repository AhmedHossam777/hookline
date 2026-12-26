package dev.hookline.query;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import tools.jackson.databind.JsonNode;

public interface DeliveryApi {
	@GetExchange("/internal/attempts")
	ResponseEntity<JsonNode> attempts(@RequestParam("eventId") String id);
}
