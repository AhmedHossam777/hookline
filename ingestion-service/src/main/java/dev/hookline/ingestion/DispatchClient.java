package dev.hookline.ingestion;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

@Component
public class DispatchClient {
	public record Target(String subscriptionId, String targetUrl) {}

	private record Command(String eventId, String eventType, JsonNode payload,
	                       String subscriptionId, String targetUrl) {}

	public record Receipt(String subscriptionId, int statusCode) {}

	private final RestClient subscriptions;
	private final RestClient delivery;

	public DispatchClient(@Value("${hookline.subscription-url}") String subscriptionUrl,
	                      @Value("${hookline.delivery-url}") String deliveryUrl) {
		var client = HttpClient.newBuilder()
		                       .connectTimeout(Duration.ofSeconds(2))
		                       .followRedirects(HttpClient.Redirect.NEVER)
		                       .build();
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(Duration.ofSeconds(6));
		subscriptions = RestClient.builder().baseUrl(subscriptionUrl).requestFactory(factory).build();
		delivery = RestClient.builder().baseUrl(deliveryUrl).requestFactory(factory).build();
	}

	public Target[] targets(String type) {

		Target[] targets = subscriptions.get()
				.uri("/internal/targets?type={type}", type)
				.retrieve().body(Target[].class);

		if (targets == null) {
			throw new RestClientException("Missing target list");
		}
		for (Target t : targets) {
			if (t == null || t.subscriptionId() == null || t.subscriptionId().isBlank()
							|| t.targetUrl() == null || t.targetUrl().isBlank()) {
				throw new RestClientException("Invalid target");
			}
		}
		return targets;
	}

	public Receipt deliver(IncomingEvent event, Target target) {
		var command = new Command(event.id(), event.eventType(), event.payload(),
						target.subscriptionId(), target.targetUrl());

		Receipt receipt = delivery.post()
				.uri("/internal/attempts")
				.contentType(MediaType.APPLICATION_JSON)
				.body(command)
				.retrieve().body(Receipt.class);

		if (receipt == null || !target.subscriptionId().equals(receipt.subscriptionId())
						|| receipt.statusCode() < 100 || receipt.statusCode() > 599) {
			throw new RestClientException("Invalid delivery receipt");
		}
		return receipt;
	}
}
