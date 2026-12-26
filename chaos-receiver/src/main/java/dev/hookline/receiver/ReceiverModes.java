package dev.hookline.receiver;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ReceiverModes {
	private static final Map<String, ReceiverMode> DEFAULTS = Map.of(
			"warehouse", ReceiverMode.FAST,
			"accounting", ReceiverMode.FAIL);

	private final Map<String, ReceiverMode> overrides = new ConcurrentHashMap<>();

	// getter to get the current mode of receiver
	public ReceiverMode current(String name) {
		return overrides.getOrDefault(name, defaultFor(name));
	}

	// sett current mode of receiver
	public ReceiverMode set(String name, ReceiverMode mode) {
		defaultFor(name);
		overrides.put(name, mode);
		return mode;
	}

	public ReceiverMode reset(String name) {
		ReceiverMode original = defaultFor(name);
		overrides.remove(name);
		return original;
	}

	private ReceiverMode defaultFor(String name) {
		ReceiverMode mode = DEFAULTS.get(name);
		if (mode == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown receiver");
		}
		return mode;
	}
}
