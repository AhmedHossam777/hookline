package dev.hookline.ingestion;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClientException;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@TestConfiguration(proxyBeanMethods = false)
class IngestionTestDatabase {
	@Bean
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return new PostgreSQLContainer("postgres:17").withDatabaseName("ingestion_test");
	}
}

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.flyway.create-schemas=true",
		"spring.datasource.url=jdbc:postgresql://127.0.0.1:1/unused"
})
@Import(IngestionTestDatabase.class)
class IngestionIntegrationTest {
	@LocalServerPort int port;
	@Autowired JdbcTemplate db;
	@Autowired DataSource dataSource;
	@MockitoBean(enforceOverride = true) DispatchClient dispatch;

	private final JsonMapper json = JsonMapper.builder().build();

	@BeforeEach
	void checkDatabase() {
		assertEquals("ingestion_test", db.queryForObject("select current_database()", String.class));
	}

	@Test
	void commitIsVisibleBeforeLookupAndRetryCannotOverwriteTheEvent() throws Exception {
		var visible = new AtomicInteger(-1);
		when(dispatch.targets("order.paid")).thenAnswer(call -> {
			// Borrow directly from the pool so we cannot read the writer's uncommitted row.
			try (var connection = dataSource.getConnection();
			     var statement = connection.createStatement();
			     var rows = statement.executeQuery(
					     "select count(*) from ingestion.events where id = 'evt-gap'")) {
				rows.next();
				visible.set(rows.getInt(1));
			}
			throw new RestClientException("Subscription unavailable");
		});

		var first = post("evt-gap", 42);
		assertEquals(502, first.statusCode(), first.body());
		assertEquals(json.readTree("""
				{"eventId":"evt-gap","state":"DISPATCH_INCOMPLETE","receipts":[]}
				"""), json.readTree(first.body()));
		assertEquals(1, visible.get(), "A second connection must see the event during lookup");

		var duplicate = post("evt-gap", 99);
		assertEquals(409, duplicate.statusCode(), duplicate.body());
		assertEquals(json.readTree("""
				{"eventId":"evt-gap","state":"ID_EXISTS","receipts":[]}
				"""), json.readTree(duplicate.body()));
		assertEquals("42", db.queryForObject("""
				select payload ->> 'orderId' from ingestion.events where id = 'evt-gap'
				""", String.class));
		verify(dispatch).targets("order.paid");
		verifyNoMoreInteractions(dispatch);
	}

	@Test
	void aSuccessfulEmptyLookupIsNotAnOutage() throws Exception {
		when(dispatch.targets("order.paid")).thenReturn(new DispatchClient.Target[0]);

		var response = post("evt-none", 43);
		assertEquals(200, response.statusCode(), response.body());
		assertEquals(json.readTree("""
				{"eventId":"evt-none","state":"NO_MATCH","receipts":[]}
				"""), json.readTree(response.body()));
		verify(dispatch).targets("order.paid");
		verifyNoMoreInteractions(dispatch);
	}

	@Test
	void keepsOnlyConfirmedReceiptsWhenTheNextDeliveryFails() throws Exception {
		var first = new DispatchClient.Target("sub-1", "https://one.example/paid");
		var second = new DispatchClient.Target("sub-2", "https://two.example/paid");
		var third = new DispatchClient.Target("sub-3", "https://three.example/paid");
		when(dispatch.targets("order.paid"))
				.thenReturn(new DispatchClient.Target[]{first, second, third});
		when(dispatch.deliver(any(), eq(first)))
				.thenReturn(new DispatchClient.Receipt("sub-1", 204));
		when(dispatch.deliver(any(), eq(second)))
				.thenThrow(new RestClientException("Delivery returned 502"));

		var response = post("evt-partial", 44);
		assertEquals(502, response.statusCode(), response.body());
		assertEquals(json.readTree("""
				{"eventId":"evt-partial","state":"DISPATCH_INCOMPLETE",
				 "receipts":[{"subscriptionId":"sub-1","statusCode":204}]}
				"""), json.readTree(response.body()));
		assertEquals(1, db.queryForObject("""
				select count(*) from ingestion.events where id = 'evt-partial'
				""", Integer.class));
		var order = inOrder(dispatch);
		order.verify(dispatch).targets("order.paid");
		order.verify(dispatch).deliver(any(), eq(first));
		order.verify(dispatch).deliver(any(), eq(second));
		verify(dispatch, never()).deliver(any(), eq(third));
		verifyNoMoreInteractions(dispatch);
	}

	private HttpResponse<String> post(String id, int orderId) throws Exception {
		String body = """
				{"id":"%s","eventType":"order.paid","payload":{"orderId":%d}}
				""".formatted(id, orderId);
		var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/events"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body))
				.build();
		try (var client = HttpClient.newHttpClient()) {
			return client.send(request, HttpResponse.BodyHandlers.ofString());
		}
	}
}
