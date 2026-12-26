package dev.hookline.receiver;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
public class LabReceiver {
	private final ReceiverModes modes;

	public LabReceiver(ReceiverModes modes) {
		this.modes = modes;
	}

	@PostMapping("/hooks/{name}")
	public ResponseEntity<Void> receive(@PathVariable("name") String name,
	                                    @RequestBody JsonNode event) {
		ReceiverMode mode = modes.current(name);
		String id = event.path("eventId").asString();
		long start = System.nanoTime();
		System.out.printf("start receiver=%s event=%s mode=%s%n", name, id, mode);

		if (mode.delayMs() > 0) {
			try {
				Thread.sleep(mode.delayMs());
			} catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				return ResponseEntity.status(503).build();
			}
		}

		long elapsedMs = (System.nanoTime() - start) / 1_000_000;
		System.out.printf("finish receiver=%s event=%s planned=%d elapsedMs=%d%n",
				name, id, mode.status(), elapsedMs);
		return ResponseEntity.status(mode.status()).build();
	}
}
