package dev.hookline.delivery;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpClient;
import java.util.Set;

@Slf4j
@Component
public class WebhookClient {

	private record Webhook(String eventId, String eventType, JsonNode payload) {}

	private final Set<String> allowed;
	private final RestClient http;

	public WebhookClient(@Value("${hookline.receiver-url}") String receiverUrl,
	                     WebhookTimeouts timeouts) {
		allowed = Set.of(receiverUrl + "/hooks/warehouse", receiverUrl + "/hooks/accounting");
		var client = HttpClient.newBuilder()
		                       .connectTimeout(timeouts.connectTimeout())
		                       .followRedirects(HttpClient.Redirect.NEVER)
		                       .build();
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(timeouts.readTimeout());
		http = RestClient.builder().requestFactory(factory).build();
		log.info("Webhook timeouts connect={} read={}", timeouts.connectTimeout(), timeouts.readTimeout());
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
