package dev.hookline.delivery;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Set;

@Component
public class WebhookClient {
	private record Webhook(String eventId, String eventType, JsonNode payload) {}

	private final Set<String> allowed;
	private final RestClient http;

	public WebhookClient(@Value("${hookline.receiver-url}") String receiverUrl) {
		allowed = Set.of(receiverUrl + "/hooks/warehouse", receiverUrl + "/hooks/accounting");
		var client = HttpClient.newBuilder()
		                       .connectTimeout(Duration.ofSeconds(2))
		                       .followRedirects(HttpClient.Redirect.NEVER)
		                       .build();
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(Duration.ofSeconds(3));
		http = RestClient.builder().requestFactory(factory).build();
	}

	public int send(String url, String eventId, String eventType, JsonNode payload) {
		if (url == null || !allowed.contains(url)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown target");
		}

		return http.post().uri(url)
		           .contentType(MediaType.APPLICATION_JSON)
		           .body(new Webhook(eventId, eventType, payload))
		           .exchange((request, response) -> response.getStatusCode().value());
	}
}
