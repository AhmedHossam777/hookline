package dev.hookline.delivery;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;
import org.springframework.cloud.context.config.annotation.RefreshScope;

import java.time.Duration;

@RefreshScope
@ConfigurationProperties(prefix = "hookline.webhook", ignoreUnknownFields = false)
public class WebhookTimeouts {
	private final Duration connectTimeout;
	private final Duration readTimeout;

	@ConstructorBinding
	public WebhookTimeouts(Duration connectTimeout, Duration readTimeout) {
		this.connectTimeout = checked("connect-timeout", connectTimeout);
		this.readTimeout = checked("read-timeout", readTimeout);
	}

	public Duration connectTimeout() {
		return connectTimeout;
	}

	public Duration readTimeout() {
		return readTimeout;
	}

	private static Duration checked(String key, Duration value) {
		if (value == null || value.compareTo(Duration.ofMillis(1)) < 0) {
			throw new IllegalArgumentException("hookline.webhook." + key + " must be at least 1ms");
		}
		return value;
	}
}
