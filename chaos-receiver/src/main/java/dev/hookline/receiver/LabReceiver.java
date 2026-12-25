package dev.hookline.receiver;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
class LabReceiver {
	@PostMapping("/hooks/{name}")
	ResponseEntity<Void> receive(@PathVariable String name, @RequestBody JsonNode event) {
		int status = switch (name) {
			case "warehouse" -> 204;
			case "accounting" -> 503;
			default -> 404;
		};
		System.out.printf("receiver=%s event=%s status=%d%n",
						name, event.path("eventId").asString(), status);
		return ResponseEntity.status(status).build();
	}
}