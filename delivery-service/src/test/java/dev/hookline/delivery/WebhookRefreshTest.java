package dev.hookline.delivery;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;
import org.springframework.cloud.context.scope.refresh.RefreshScope;
import org.springframework.context.annotation.Import;
import org.springframework.web.client.ResourceAccessException;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.net.http.HttpTimeoutException;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookRefreshTest {
	@TestConfiguration(proxyBeanMethods = false)
	@EnableConfigurationProperties(WebhookTimeouts.class)
	@Import(WebhookClient.class)
	static class ClientOnly {}

	@Test
	void oneInjectedClientUsesTheNewDeadlineAfterRefresh() throws Exception {
		var receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		receiver.createContext("/hooks/accounting", exchange -> {
			try (exchange) {
				exchange.getRequestBody().readAllBytes();
				Thread.sleep(750);
				exchange.sendResponseHeaders(204, -1);
			} catch (InterruptedException interrupted) {
				Thread.currentThread().interrupt();
			}
		});
		receiver.start();
		try {
			String base = "http://127.0.0.1:" + receiver.getAddress().getPort();
			String url = base + "/hooks/accounting";
			var payload = new JsonMapper().createObjectNode();

			new ApplicationContextRunner()
					.withConfiguration(AutoConfigurations.of(RefreshAutoConfiguration.class))
					.withUserConfiguration(ClientOnly.class)
					.withPropertyValues("hookline.receiver-url=" + base,
							"hookline.webhook.connect-timeout=2s",
							"hookline.webhook.read-timeout=250ms")
					.run(context -> {
						assertThat(context).hasNotFailed();
						var client = context.getBean(WebhookClient.class);
						var timeouts = context.getBean(WebhookTimeouts.class);
						assertThat(timeouts.readTimeout()).isEqualTo(Duration.ofMillis(250));
						assertThatThrownBy(() -> client.send(url, "short", "paid", payload))
								.isInstanceOf(ResourceAccessException.class)
								.hasRootCauseInstanceOf(HttpTimeoutException.class);

						TestPropertyValues.of("hookline.webhook.read-timeout=5s")
								.applyTo(context.getEnvironment());
						assertThat(timeouts.readTimeout()).isEqualTo(Duration.ofMillis(250));

						context.getBean(RefreshScope.class).refreshAll();

						assertThat(timeouts.readTimeout()).isEqualTo(Duration.ofSeconds(5));
						assertThat(client.send(url, "long", "paid", payload)).isEqualTo(204);
					});
		} finally {
			receiver.stop(0);
		}
	}
}
