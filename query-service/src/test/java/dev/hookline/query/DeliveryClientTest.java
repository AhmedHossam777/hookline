package dev.hookline.query;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class DeliveryClientTest {
	private static final String ORIGIN = "http://delivery.test";
	private static final String URL = ORIGIN + "/internal/attempts?eventId=evt-42";
	private final JsonMapper json = JsonMapper.builder().build();
	private MockRestServiceServer server;
	private DeliveryHistory history;

	@BeforeEach
	void connect() {
		var builder = OwnerClients.builder(ORIGIN);
		server = MockRestServiceServer.bindTo(builder).build();
		history = new DeliveryHistory(OwnerClients.bind(DeliveryApi.class, builder.build()));
	}

	@AfterEach
	void verifyRequests() {
		server.verify();
	}

	@Test
	void readsBothPublishedExamples() throws IOException {
		var file = Path.of("..", "contracts", "attempt-history-v1.json");
		JsonNode examples = json.readTree(Files.readString(file));
		assertTrue(examples.isArray());
		assertEquals(2, examples.size());

		for (JsonNode example : examples) {
			server.expect(requestTo(ORIGIN + example.path("uri").asString()))
					.andExpect(method(HttpMethod.GET))
					.andRespond(withSuccess(example.path("body").toString(), MediaType.APPLICATION_JSON));
		}
		for (JsonNode example : examples) {
			List<Attempt> rows = history.forEvent(example.path("eventId").asString());
			assertEquals(example.path("body"), json.valueToTree(rows));
		}
	}

	@Test
	void toleratesAnExtraField() {
		server.expect(requestTo(URL)).andRespond(withSuccess("""
				[{"subscriptionId":"sub-7","attemptNo":1,"sentTo":"https://a.example",
				  "statusCode":204,"elapsedMs":19}]
				""", MediaType.APPLICATION_JSON));

		assertEquals(List.of(new Attempt("sub-7", 1, "https://a.example", 204)),
				history.forEvent("evt-42"));
	}

	@Test
	void renamedDestinationMakesTheReportFail() {
		server.expect(requestTo(URL)).andRespond(withSuccess("""
				[{"subscriptionId":"sub-7","attemptNo":1,
				  "targetUrl":"https://warehouse.example/paid","statusCode":204}]
				""", MediaType.APPLICATION_JSON));
		var reports = new Reports(
				id -> ResponseEntity.ok(new Event[]{new Event(id, "order.paid")}),
				history,
				request -> fail("Never enrich invalid receipts"));

		var error = assertThrows(ResponseStatusException.class, () -> reports.report("evt-42"));
		assertEquals(HttpStatus.BAD_GATEWAY, error.getStatusCode());
		assertTrue(error.getCause().getMessage().contains("sentTo"));
	}

	@ParameterizedTest
	@ValueSource(strings = {"\"204\"", "204.5", "null", "0", "600", "4294967500"})
	void statusMustBeAnIntegerInRange(String literal) {
		String body = """
				[{"subscriptionId":"sub-7","attemptNo":1,
				  "sentTo":"https://a.example","statusCode":%s}]
				""".formatted(literal);
		server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
		assertThrows(RestClientException.class, () -> history.forEvent("evt-42"));
	}

	@Test
	void noContentIsNotAnEmptyHistory() {
		server.expect(requestTo(URL)).andRespond(withNoContent());
		assertThrows(RestClientException.class, () -> history.forEvent("evt-42"));
	}

	@Test
	void serviceFailureIsNotAnEmptyHistory() {
		server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
		assertThrows(RestClientException.class, () -> history.forEvent("evt-42"));
	}
}
