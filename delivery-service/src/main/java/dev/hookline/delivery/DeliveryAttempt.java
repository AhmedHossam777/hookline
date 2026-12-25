package dev.hookline.delivery;

import jakarta.persistence.*;
import lombok.Getter;
import org.springframework.data.domain.Persistable;

@Entity
@Table(schema = "delivery", name = "attempts")
public class DeliveryAttempt implements Persistable<AttemptId> {
	@EmbeddedId
	private AttemptId id;

	@Getter
	@Column(name = "target_url", nullable = false, updatable = false)
	private String targetUrl;

	@Getter
	@Column(name = "status_code", nullable = false, updatable = false)
	private int statusCode;

	@Transient
	private boolean newRow = true;

	protected DeliveryAttempt() {}

	public DeliveryAttempt(AttemptId id, String targetUrl, int statusCode) {
		this.id = id;
		this.targetUrl = targetUrl;
		this.statusCode = statusCode;
	}

	@Override
	public AttemptId getId() {
		return id;
	}

	@Override
	public boolean isNew() {
		return newRow;
	}

	@PostLoad
	@PostPersist
	private void markStored() {
		newRow = false;
	}
}
