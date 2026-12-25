package dev.hookline.subscription;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

interface SubscriptionRepository extends JpaRepository<Subscription, String> {
	List<Subscription> findByEventTypeAndActiveTrueOrderByIdAsc(String eventType);

	List<Subscription> findByIdInOrderByIdDesc(List<String> ids);

	// Check the event type in the same write, even for concurrent registrations.
	@Transactional
	@Modifying
	@NativeQuery("""
			INSERT INTO subscriptions.targets AS existing (id, event_type, callback_url, active)
			VALUES (:id, :eventType, :callbackUrl, :active)
			ON CONFLICT (id) DO UPDATE
			SET callback_url = EXCLUDED.callback_url, active = EXCLUDED.active
			WHERE existing.event_type = EXCLUDED.event_type
			""")
	int upsert(String id, String eventType, String callbackUrl, boolean active);
}
