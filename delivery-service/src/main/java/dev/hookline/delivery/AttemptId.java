package dev.hookline.delivery;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;

@Embeddable
public record AttemptId(
				@Column(name = "event_id", nullable = false) String eventId,
				@Column(name = "subscription_id", nullable = false) String subscriptionId,
				@Column(name = "attempt_no", nullable = false) int attemptNo
) implements Serializable {}
