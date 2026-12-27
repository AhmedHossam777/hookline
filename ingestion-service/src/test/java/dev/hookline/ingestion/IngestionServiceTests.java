package dev.hookline.ingestion;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentLinkedQueue;

import static dev.hookline.ingestion.IngestionService.State.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class IngestionServiceTests {
	private final JsonMapper json = new JsonMapper();
	private final IncomingEvent event = new IncomingEvent("evt1", "order.created", json.readTree("{\"amount\":42}"));
	private final ConcurrentLinkedQueue<JsonNode> commands = new ConcurrentLinkedQueue<>();
	private HttpServer server;
	private DispatchClient dispatch;
	private IngestionService ingestion;

	@BeforeEach
	void setUp() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/internal/attempts", request -> {
			var command = json.readTree(request.getRequestBody());
			commands.add(command);
			respond(request, 200, json.writeValueAsString(new DispatchClient.Receipt(
					command.get("subscriptionId").asString(), 204)));
		});
		server.start();
		String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
		var events = mock(EventRepository.class);
		when(events.insertOnce(event.id(), event.eventType(), event.payload().toString())).thenReturn(1, 0);
		dispatch = new DispatchClient(baseUrl, baseUrl);
		ingestion = new IngestionService(events, dispatch);
	}

	@AfterEach
	void stop() {
		dispatch.closeTransport();
		server.stop(0);
	}

	@Test
	void dispatchesOneCommandPerMatchAndSkipsDuplicateEvents() {
		server.createContext("/internal/targets", request -> {
			if ("GET".equals(request.getRequestMethod()) && "type=order.created".equals(request.getRequestURI().getQuery())) {
				respond(request, 200, """
						[{"subscriptionId":"a","targetUrl":"http://receiver/hooks/warehouse"},
						 {"subscriptionId":"b","targetUrl":"http://receiver/hooks/accounting"}]
						""");
			} else {
				respond(request, 400, "{}");
			}
		});
		var result = ingestion.ingest(event);
		assertThat(result.state()).isEqualTo(ATTEMPTS_RECORDED);
		assertThat(result.receipts()).extracting(DispatchClient.Receipt::subscriptionId).containsExactly("a", "b");
		assertThat(ingestion.ingest(event).state()).isEqualTo(ID_EXISTS);
		assertThat(commands).hasSize(2);
		assertThat(commands.peek()).isEqualTo(json.readTree("""
				{"eventId":"evt1","eventType":"order.created","payload":{"amount":42},
				 "subscriptionId":"a","targetUrl":"http://receiver/hooks/warehouse"}
				"""));
	}

	@Test
	void noMatchSkipsDelivery() {
		server.createContext("/internal/targets", request -> respond(request, 200, "[]"));
		assertThat(ingestion.ingest(event).state()).isEqualTo(NO_MATCH);
		assertThat(commands).isEmpty();
	}

	@Test
	void failedLookupIsDistinctFromNoMatch() {
		server.createContext("/internal/targets", request -> respond(request, 503, "{}"));
		assertThat(ingestion.ingest(event).state()).isEqualTo(DISPATCH_INCOMPLETE);
		assertThat(commands).isEmpty();
	}

	private static void respond(HttpExchange request, int status, String body) throws IOException {
		try (request) {
			byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
			request.getResponseHeaders().set("Content-Type", "application/json");
			request.sendResponseHeaders(status, bytes.length);
			request.getResponseBody().write(bytes);
		}
	}
}
