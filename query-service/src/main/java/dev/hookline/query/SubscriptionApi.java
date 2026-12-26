package dev.hookline.query;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;

record Lookup(List<String> ids) {}
record Current(String id, Boolean active, String url) {}

public interface SubscriptionApi {
	@PostExchange(value = "/internal/subscriptions/lookup",
			contentType = MediaType.APPLICATION_JSON_VALUE)
	ResponseEntity<Current[]> lookup(@RequestBody Lookup request);
}
