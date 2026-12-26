package dev.hookline.query;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;

record Event(String eventId, String eventType) {}

public interface IngestionApi {
	@GetExchange("/internal/events")
	ResponseEntity<Event[]> find(@RequestParam("eventId") String id);
}
