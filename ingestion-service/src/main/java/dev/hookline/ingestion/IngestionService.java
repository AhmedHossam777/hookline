package dev.hookline.ingestion;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import dev.hookline.ingestion.DispatchClient.Receipt;

@Service
public class IngestionService {
	public enum State {
		ID_EXISTS, NO_MATCH, ATTEMPTS_RECORDED, DISPATCH_INCOMPLETE
	}

	public record Report(String eventId, State state, List<Receipt> receipts) {}

	private final EventRepository events;
	private final DispatchClient dispatch;

	public IngestionService(EventRepository events, DispatchClient dispatch) {
		this.events = events;
		this.dispatch = dispatch;
	}

	// here we store all incoming events, get the target and then deliver that event to the wanted targets
	public Report ingest(IncomingEvent event) {
		int inserted = events.insertOnce(event.id(), event.eventType(),
						event.payload().toString());
		if (inserted == 0) {
			return new Report(event.id(), State.ID_EXISTS, List.of());
		}

		var receipts = new ArrayList<Receipt>();
		// in the for loop () is a query to the subscription
		try {
			for (var target : dispatch.targets(event.eventType())) {
				// a command to delivery
				receipts.add(dispatch.deliver(event, target));
			}
		} catch (RestClientException ex) {
			return new Report(event.id(), State.DISPATCH_INCOMPLETE, List.copyOf(receipts));
		}

		State state = receipts.isEmpty() ? State.NO_MATCH : State.ATTEMPTS_RECORDED;
		return new Report(event.id(), state, List.copyOf(receipts));
	}
}