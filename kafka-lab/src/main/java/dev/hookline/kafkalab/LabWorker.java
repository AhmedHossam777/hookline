package dev.hookline.kafkalab;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@Profile("worker")
public class LabWorker {
	private final String worker;
	private final String group;

	public LabWorker(@Value("${lab.worker}") String worker,
	                 @Value("${lab.group}") String group) {
		this.worker = worker;
		this.group = group;
	}

	@KafkaListener(topics = "${lab.topic}", groupId = "${lab.group}", clientIdPrefix = "${lab.worker}")
	public void receive(ConsumerRecord<String, String> record) {
		System.out.printf("READ worker=%s group=%s key=%s event=%s p=%d offset=%d%n",
				worker, group, record.key(), record.value(), record.partition(), record.offset());
	}
}
