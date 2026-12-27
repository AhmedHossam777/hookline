package dev.hookline.delivery;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
				"spring.datasource.url=jdbc:tc:postgresql:17:///delivery_jpa",
				"spring.datasource.username=test",
				"spring.datasource.password=test",
				"spring.flyway.create-schemas=true"
})
class DeliveryTimestampJpaTest {
	@Autowired AttemptRepository attempts;
	@Autowired DeliveryService delivery;

	@Test
	void databaseStampsTheInsertAndHistoryKeepsItsOriginalFields() {
		var id = new AttemptId("evt-time", "sub-7", 1);
		String url = "<https://old.example/paid>";
		attempts.save(new DeliveryAttempt(id, url, 503));

		var rows = attempts.history("evt-time");
		assertEquals(1, rows.size());
		assertNotNull(rows.getFirst().getRecordedAt());
		assertEquals(List.of(new DeliveryService.HistoryItem("sub-7", 1, url, 503)),
						delivery.history("evt-time"));
	}
}