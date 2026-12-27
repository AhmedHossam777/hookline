package dev.hookline.configserver;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.cloud.config.server.native.search-locations=classpath:/config-fixture/"
})
class ConfigServerTest {
	@LocalServerPort int port;

	@Test
	void profileOverridesTheServiceDefault() {
		var normal = fetch("delivery-service", "default");
		var central = fetch("delivery-service", "central");

		assertEquals("2s", firstValue(normal, "hookline.webhook.read-timeout"));
		assertEquals("250ms", firstValue(central, "hookline.webhook.read-timeout"));
		assertEquals("shared", firstValue(central, "lab.marker"));
	}

	@Test
	void anotherServiceGetsTheSharedKeyOnly() {
		var ingestion = fetch("ingestion-service", "central");

		assertEquals("shared", firstValue(ingestion, "lab.marker"));
		assertNull(firstValue(ingestion, "hookline.webhook.read-timeout"));
	}

	private JsonNode fetch(String name, String profile) {
		var body = RestClient.create("http://127.0.0.1:" + port)
				.get().uri("/{name}/{profile}", name, profile)
				.retrieve().body(JsonNode.class);
		assertNotNull(body);
		assertEquals(name, body.path("name").asString());
		assertEquals(profile, body.path("profiles").path(0).asString());
		return body;
	}

	private static String firstValue(JsonNode environment, String key) {
		for (var layer : environment.path("propertySources")) {
			var value = layer.path("source").get(key);
			if (value != null) {
				return value.asString();
			}
		}
		return null;
	}
}
