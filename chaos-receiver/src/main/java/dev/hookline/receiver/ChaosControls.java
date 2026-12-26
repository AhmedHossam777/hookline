package dev.hookline.receiver;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Profile("chaos")
@RestController
@RequestMapping("/lab/receivers/{name}")
public class ChaosControls {
	public record Setting(String name, ReceiverMode mode, int delayMs, int plannedStatus) {}

	private final ReceiverModes modes;

	public ChaosControls(ReceiverModes modes) {
		this.modes = modes;
	}

	@GetMapping
	public Setting get(@PathVariable("name") String name) {
		return describe(name, modes.current(name));
	}

	@PutMapping
	public Setting change(@PathVariable("name") String name,
	                      @RequestParam("mode") ReceiverMode mode) {
		return describe(name, modes.set(name, mode));
	}

	@DeleteMapping
	public Setting reset(@PathVariable("name") String name) {
		return describe(name, modes.reset(name));
	}

	private Setting describe(String name, ReceiverMode mode) {
		return new Setting(name, mode, mode.delayMs(), mode.status());
	}
}
