package dev.hookline.query;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class Reports {
	public enum LookupState { SKIPPED, OK, UNAVAILABLE }
	public record Line(Attempt attempt, Current current) {}
	public record Report(Event event, LookupState subscriptionLookup, List<Line> lines) {}

	private final IngestionApi events;
	private final DeliveryHistory history;
	private final SubscriptionApi subscriptions;

	public Reports(IngestionApi events, DeliveryHistory history, SubscriptionApi subscriptions) {
		this.events = events;
		this.history = history;
		this.subscriptions = subscriptions;
	}

	public Report report(String id) {
		Event event;
		List<Attempt> attempts;
		try {
			Event[] hits = body(events.find(id));
			if (hits.length == 0) {
				throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown event");
			}
			if (hits.length != 1 || hits[0] == null || !id.equals(hits[0].eventId())
					|| blank(hits[0].eventType())) {
				throw new RestClientException("Unexpected event summary");
			}
			event = hits[0];
			attempts = history.forEvent(id);
		} catch (RestClientException ex) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					"Required event or history unavailable", ex);
		}

		if (attempts.isEmpty()) {
			return new Report(event, LookupState.SKIPPED, List.of());
		}

		List<String> ids = attempts.stream().map(Attempt::subscriptionId).distinct().toList();
		try {
			Map<String, Current> byId = currentById(ids);
			return assemble(event, attempts, LookupState.OK, byId);
		} catch (RestClientException ex) {
			return assemble(event, attempts, LookupState.UNAVAILABLE, Map.of());
		}
	}

	private Map<String, Current> currentById(List<String> ids) {
		var requested = Set.copyOf(ids);
		var rows = body(subscriptions.lookup(new Lookup(ids)));
		var byId = new HashMap<String, Current>();
		for (Current row : rows) {
			if (row == null || blank(row.id()) || row.active() == null || blank(row.url())
					|| !requested.contains(row.id()) || byId.containsKey(row.id())) {
				throw new RestClientException("Unexpected subscription row");
			}
			byId.put(row.id(), row);
		}
		return byId;
	}

	private static Report assemble(Event event, List<Attempt> attempts,
	                               LookupState state, Map<String, Current> byId) {
		var lines = attempts.stream()
				.map(a -> new Line(a, byId.get(a.subscriptionId())))
				.toList();
		return new Report(event, state, lines);
	}

	private static <T> T body(ResponseEntity<T> response) {
		T value = response.getBody();
		if (response.getStatusCode().value() != 200 || value == null) {
			throw new RestClientException("Expected HTTP 200 with a body");
		}
		return value;
	}

	private static boolean blank(String value) {
		return value == null || value.isBlank();
	}
}
