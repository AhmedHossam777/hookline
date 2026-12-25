package dev.hookline.subscription;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "targets", schema = "subscriptions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Subscription {
	@Id
	private String id;

	@Column(name = "event_type", nullable = false, updatable = false)
	private String eventType;

	@Column(name = "callback_url", nullable = false)
	private String callbackUrl;

	@Column(nullable = false)
	private boolean active;
}
