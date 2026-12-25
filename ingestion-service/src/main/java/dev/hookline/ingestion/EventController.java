package dev.hookline.ingestion;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class EventController {
	private final IngestionService ingestion;

	public EventController(IngestionService ingestion) {
		this.ingestion = ingestion;
	}

	@PostMapping("/events")
	public ResponseEntity<IngestionService.Report> accept(@RequestBody IncomingEvent event) {
		if (!event.valid()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid event");
		}
		var report = ingestion.ingest(event);
		HttpStatus status = switch (report.state()) {
			case ID_EXISTS -> HttpStatus.CONFLICT;
			case DISPATCH_INCOMPLETE -> HttpStatus.BAD_GATEWAY;
			case NO_MATCH, ATTEMPTS_RECORDED -> HttpStatus.OK;
		};
		return ResponseEntity.status(status).body(report);
	}
}