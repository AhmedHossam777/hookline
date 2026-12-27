package dev.hookline.delivery;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

// You're telling Spring to look for configuration properties starting with hookline.webhook and use their values to
// construct this object.
@ConfigurationProperties(prefix = "hookline.webhook", ignoreUnknownFields = false)
public record WebhookTimeouts(Duration connectTimeout, Duration readTimeout) {
	public WebhookTimeouts {
		check("connect-timeout", connectTimeout);
		check("read-timeout", readTimeout);
	}

	private static void check(String key, Duration value) {
		if (value == null || value.compareTo(Duration.ofMillis(1)) < 0) {
			throw new IllegalArgumentException("hookline.webhook." + key + " must be at least 1ms");
		}
	}
}
