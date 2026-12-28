package dev.hookline.kafkalab;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("publish")
public class LabPublisher implements ApplicationRunner {
	private static final List<String> SUBSCRIPTIONS = List.of("sub-01", "sub-02", "sub-05");

	private final KafkaTemplate<String, String> kafka;
	private final String topic;
	private final String batch;

	public LabPublisher(KafkaTemplate<String, String> kafka,
	                    @Value("${lab.topic}") String topic,
	                    @Value("${lab.batch}") String batch) {
		this.kafka = kafka;
		this.topic = topic;
		this.batch = batch;
	}

	@Override
	public void run(ApplicationArguments args) throws Exception {
		for (int order = 1; order <= 2; order++) {
			String eventId = "evt-" + batch + "-" + order;
			for (String subscriptionId : SUBSCRIPTIONS) {
				var result = kafka.send(topic, subscriptionId, eventId).get(15, TimeUnit.SECONDS);
				var metadata = result.getRecordMetadata();
				System.out.printf("SENT key=%s event=%s p=%d offset=%d%n",
						subscriptionId, eventId, metadata.partition(), metadata.offset());
			}
		}
	}
}
