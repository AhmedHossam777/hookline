package dev.hookline.delivery;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/internal/attempts")
public class AttemptController {
	private final DeliveryService delivery;

	public AttemptController(DeliveryService delivery) {
		this.delivery = delivery;
	}

	@PostMapping
	public DeliveryService.Receipt send(@RequestBody DeliveryService.Command command) {
		return delivery.deliver(command);
	}

	@GetMapping
	public List<DeliveryService.HistoryItem> history(@RequestParam("eventId") String id) {
		return delivery.history(id);
	}
}