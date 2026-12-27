package dev.hookline.ingestion;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DispatchRoutingTest {
	private final LoadBalancerClient balancer = mock(LoadBalancerClient.class);
	private final DispatchClient client = new DispatchRouting().discoveredDispatch(balancer);
	private final JsonMapper json = new JsonMapper();
	private final List<HttpServer> workers = new ArrayList<>();
	private final ConcurrentLinkedQueue<String> calls = new ConcurrentLinkedQueue<>();

	@AfterEach
	void stop() {
		client.closeTransport();
		workers.forEach(server -> server.stop(0));
	}

	@Test
	void anEmptyRegistryIsNotAnEmptyTargetList() {
		assertThatThrownBy(() -> client.targets("order.paid"))
				.isInstanceOf(RestClientException.class)
				.hasMessage("No instance for subscription-service");
	}

	@Test
	void oneClientCanSendTwoCommandsToDifferentPorts() throws IOException {
		var first = worker("A");
		var second = worker("B");
		when(balancer.choose("delivery-service")).thenReturn(first, second);

		var target = new DispatchClient.Target("sub-1", "http://receiver/hooks/warehouse");
		for (String id : List.of("evt-1", "evt-2")) {
			var event = new IncomingEvent(id, "order.paid", json.createObjectNode());
			assertThat(client.deliver(event, target).statusCode()).isEqualTo(204);
		}
		assertThat(calls).containsExactly(
				"A evt-1 http://receiver/hooks/warehouse",
				"B evt-2 http://receiver/hooks/warehouse");
	}

	private DefaultServiceInstance worker(String name) throws IOException {
		var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/internal/attempts", exchange -> {
			try (exchange) {
				var body = json.readTree(exchange.getRequestBody());
				calls.add(name + " " + body.path("eventId").asString()
						+ " " + body.path("targetUrl").asString());
				byte[] response = """
						{"subscriptionId":"sub-1","statusCode":204}
						""".getBytes(StandardCharsets.UTF_8);
				exchange.getResponseHeaders().set("Content-Type", "application/json");
				exchange.sendResponseHeaders(200, response.length);
				exchange.getResponseBody().write(response);
			}
		});
		server.start();
		workers.add(server);
		return new DefaultServiceInstance(name, "delivery-service", "127.0.0.1",
				server.getAddress().getPort(), false);
	}
}
