package dev.hookline.delivery;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookClientTests {
	@Test
	void acceptsOnlyKnownCallbacksAndReturnsTheActualReceiverStatus() throws IOException {
		var receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		receiver.createContext("/hooks/warehouse", request -> {
			try (request) {
				request.sendResponseHeaders(204, -1);
			}
		});
		receiver.createContext("/hooks/accounting", request -> {
			try (request) {
				request.sendResponseHeaders(503, -1);
			}
		});
		receiver.start();
		try {
			String base = "http://127.0.0.1:" + receiver.getAddress().getPort();
			var timeouts = new WebhookTimeouts(Duration.ofSeconds(2), Duration.ofSeconds(3));
			var client = new WebhookClient(base, timeouts);
			var payload = new JsonMapper().createObjectNode();
			assertThat(client.send(base + "/hooks/warehouse", "evt", "paid", payload)).isEqualTo(204);
			assertThat(client.send(base + "/hooks/accounting", "evt", "paid", payload)).isEqualTo(503);
			assertThatThrownBy(() -> client.send(base + "/hooks/other", "evt", "paid", payload))
					.isInstanceOf(ResponseStatusException.class);
		} finally {
			receiver.stop(0);
		}
	}
}
