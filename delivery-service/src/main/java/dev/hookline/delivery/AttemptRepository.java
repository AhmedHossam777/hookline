package dev.hookline.delivery;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AttemptRepository extends Repository<DeliveryAttempt, AttemptId> {
	boolean existsById(AttemptId id);

	<S extends DeliveryAttempt> S save(S attempt);

	@Query("""
            select a from DeliveryAttempt a
            where a.id.eventId = :eventId
            order by a.id.subscriptionId, a.id.attemptNo
            """)
	List<DeliveryAttempt> history(@Param("eventId") String eventId);
}
