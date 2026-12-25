package dev.hookline.ingestion;

import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EventRepository extends Repository<StoredEvent, String> {
	@Transactional
	@Modifying
	@NativeQuery("""
					INSERT INTO ingestion.events (id, event_type, payload)
					VALUES (:id, :type, CAST(:payload AS jsonb))
					ON CONFLICT (id) DO NOTHING
					""")
	int insertOnce(@Param("id") String id,
	               @Param("type") String type,
	               @Param("payload") String payload);

	// this return the record that we specified as dto
	@Query("""
					select new dev.hookline.ingestion.EventSummary(e.id, e.eventType)
					from StoredEvent e
					where e.id = :id
					""")
	List<EventSummary> summary(@Param("id") String id);
}