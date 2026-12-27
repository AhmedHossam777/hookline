package dev.hookline.delivery;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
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
@RefreshScope
public class WebhookClient {

	private record Webhook(String eventId, String eventType, JsonNode payload) {}

	private final Set<String> allowed;
	private final HttpClient transport;
	private final RestClient http;

	public WebhookClient(@Value("${hookline.receiver-url}") String receiverUrl,
	                     WebhookTimeouts timeouts) {
		allowed = Set.of(receiverUrl + "/hooks/warehouse", receiverUrl + "/hooks/accounting");
		var connectTimeout = timeouts.connectTimeout();
		var readTimeout = timeouts.readTimeout();
		transport = HttpClient.newBuilder()
		                      .connectTimeout(connectTimeout)
		                      .followRedirects(HttpClient.Redirect.NEVER)
		                      .build();
		var factory = new JdkClientHttpRequestFactory(transport);
		factory.setReadTimeout(readTimeout);
		http = RestClient.builder().requestFactory(factory).build();
		log.info("Webhook timeouts connect={} read={}", connectTimeout, readTimeout);
	}

	@PreDestroy
	void releaseTransport() {
		transport.shutdown();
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
