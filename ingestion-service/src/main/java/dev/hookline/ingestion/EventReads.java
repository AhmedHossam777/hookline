package dev.hookline.ingestion;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class EventReads {
	private final EventRepository events;

	@GetMapping("/internal/events")
	public List<EventSummary> find(@RequestParam("eventId") String id) {
		if (id.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing eventId");
		}
		return events.summary(id);
	}
}