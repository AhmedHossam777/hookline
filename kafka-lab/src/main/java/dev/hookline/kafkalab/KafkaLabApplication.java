package dev.hookline.kafkalab;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.config.TopicBuilder;

@SpringBootApplication
public class KafkaLabApplication {
	public static void main(String[] args) {
		var context = SpringApplication.run(KafkaLabApplication.class, args);
		if (context.getEnvironment().matchesProfiles("publish")) {
			context.close();
		}
	}

	@Bean
	NewTopic deliveryTopic(@Value("${lab.topic}") String topic) {
		return TopicBuilder.name(topic).partitions(3).replicas(1).build();
	}
}
