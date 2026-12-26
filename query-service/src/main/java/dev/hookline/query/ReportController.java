package dev.hookline.query;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class ReportController {
	private final Reports reports;

	public ReportController(Reports reports) {
		this.reports = reports;
	}

	@GetMapping("/reports")
	public Reports.Report get(@RequestParam("eventId") String id) {
		if (id.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Missing eventId");
		}
		return reports.report(id);
	}
}
