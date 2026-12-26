package dev.hookline.delivery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestConfiguration(proxyBeanMethods = false)
class DeliveryTestDatabase {
	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:17").withDatabaseName("delivery_contract");
	}
}

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.flyway.create-schemas=true",
		"spring.datasource.url=jdbc:postgresql://127.0.0.1:1/unused"
})
@Import(DeliveryTestDatabase.class)
class AttemptHistoryContractTest {
	@LocalServerPort int port;
	@Autowired JdbcTemplate db;
	@MockitoBean(enforceOverride = true) WebhookClient webhooks;

	private final JsonMapper json = JsonMapper.builder().build();
	private RestClient http;

	@BeforeEach
	void setUp() {
		assertEquals("delivery_contract", db.queryForObject("select current_database()", String.class));
		http = RestClient.create("http://127.0.0.1:" + port);
	}

	@Test
	void recordsAReceiver503AndRejectsASequentialDuplicate() {
		String target = "https://accounting.example/paid";
		when(webhooks.send(eq(target), eq("evt-write"), eq("order.paid"), any()))
				.thenReturn(503);
		String command = """
				{"eventId":"evt-write","eventType":"order.paid","payload":{"orderId":42},
				 "subscriptionId":"sub-8","targetUrl":"https://accounting.example/paid"}
				""";

		var first = send(command);
		assertEquals(json.readTree("""
				{"subscriptionId":"sub-8","statusCode":503}
				"""), first);

		var duplicate = assertThrows(RestClientResponseException.class, () -> send(command));
		assertEquals(409, duplicate.getStatusCode().value());
		verify(webhooks).send(eq(target), eq("evt-write"), eq("order.paid"), any());
		verifyNoMoreInteractions(webhooks);
		assertEquals(503, db.queryForObject("""
				select status_code from delivery.attempts
				where event_id = 'evt-write' and subscription_id = 'sub-8' and attempt_no = 1
				""", Integer.class));
	}

	@Test
	void timeoutLeavesNoConfirmedReceipt() {
		String target = "https://accounting.example/paid";
		when(webhooks.send(eq(target), eq("evt-timeout"), eq("order.paid"), any()))
				.thenThrow(new ResourceAccessException("Receiver timed out"));
		String command = """
				{"eventId":"evt-timeout","eventType":"order.paid","payload":{"orderId":45},
				 "subscriptionId":"sub-8","targetUrl":"https://accounting.example/paid"}
				""";

		var error = assertThrows(RestClientResponseException.class, () -> send(command));
		assertEquals(502, error.getStatusCode().value());
		assertEquals(0, db.queryForObject("""
				select count(*) from delivery.attempts where event_id = 'evt-timeout'
				""", Integer.class));
		verify(webhooks).send(eq(target), eq("evt-timeout"), eq("order.paid"), any());
		verifyNoMoreInteractions(webhooks);
	}

	private JsonNode send(String command) {
		var response = http.post().uri("/internal/attempts")
				.contentType(MediaType.APPLICATION_JSON)
				.body(command).retrieve().toEntity(JsonNode.class);
		assertEquals(HttpStatus.OK, response.getStatusCode());
		return response.getBody();
	}

	@Test
	void servesThePublishedExamples() throws IOException {
		db.update("""
				insert into delivery.attempts
				    (event_id, subscription_id, attempt_no, target_url, status_code)
				values
				    ('evt-42', 'sub-8', 1, 'https://accounting.example/paid', 503),
				    ('evt-42', 'sub-7', 2, 'https://warehouse.example/paid', 201),
				    ('evt-42', 'sub-7', 1, 'https://warehouse.example/paid', 204),
				    ('evt-other', 'sub-7', 1, 'https://other.example/paid', 202)
				""");

		var path = Path.of("..", "contracts", "attempt-history-v1.json");
		JsonNode examples = json.readTree(Files.readString(path));
		assertTrue(examples.isArray());
		assertEquals(2, examples.size());

		for (JsonNode example : examples) {
			String uri = example.path("uri").asString();
			var response = http.get().uri(uri).retrieve().toEntity(JsonNode.class);
			assertEquals(HttpStatus.OK, response.getStatusCode(), uri);
			var type = response.getHeaders().getContentType();
			assertNotNull(type, uri);
			assertTrue(MediaType.APPLICATION_JSON.includes(type), uri);
			assertRows(uri, example.path("body"), response.getBody());
		}
		verifyNoInteractions(webhooks);
	}

	private static void assertRows(String uri, JsonNode expected, JsonNode actual) {
		assertTrue(expected.isArray(), uri);
		assertNotNull(actual, uri);
		assertTrue(actual.isArray(), uri);
		assertEquals(expected.size(), actual.size(), uri);
		for (int index = 0; index < expected.size(); index++) {
			for (var field : expected.get(index).properties()) {
				assertEquals(field.getValue(), actual.get(index).path(field.getKey()),
						uri + " row " + index + " field " + field.getKey());
			}
		}
	}
}
