package dev.hookline.ingestion;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.function.Supplier;

import jakarta.annotation.PreDestroy;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

public class DispatchClient {
	public record Target(String subscriptionId, String targetUrl) {}

	private record Command(String eventId, String eventType, JsonNode payload,
	                       String subscriptionId, String targetUrl) {}

	public record Receipt(String subscriptionId, int statusCode) {}

	private final Supplier<String> subscriptions;
	private final Supplier<String> delivery;
	private final HttpClient transport;
	private final RestClient http;

	public DispatchClient(String subscriptionUrl, String deliveryUrl) {
		this(() -> subscriptionUrl, () -> deliveryUrl);
	}

	DispatchClient(Supplier<String> subscriptions, Supplier<String> delivery) {
		this.subscriptions = subscriptions;
		this.delivery = delivery;
		transport = HttpClient.newBuilder()
		                      .connectTimeout(Duration.ofSeconds(2))
		                      .followRedirects(HttpClient.Redirect.NEVER)
		                      .build();
		var factory = new JdkClientHttpRequestFactory(transport);
		factory.setReadTimeout(Duration.ofSeconds(6));
		http = RestClient.builder().requestFactory(factory).build();
	}

	@PreDestroy
	void closeTransport() {
		transport.shutdown();
	}

	public Target[] targets(String type) {
		Target[] targets = http.get()
				.uri(subscriptions.get() + "/internal/targets?type={type}", type)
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

		Receipt receipt = http.post()
				.uri(delivery.get() + "/internal/attempts")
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
