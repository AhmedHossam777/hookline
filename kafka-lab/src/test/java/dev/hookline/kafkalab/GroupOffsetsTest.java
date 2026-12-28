package dev.hookline.kafkalab;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.kafka.KafkaContainer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class GroupOffsetsTest {
	private static final String TOPIC = "hookline-lab-test";

	@Test
	void twoGroupsCanReadTheSameSixRecordsAfterThePublisherExits() {
		try (var broker = new KafkaContainer("apache/kafka:4.4.0")) {
			broker.start();
			String address = broker.getBootstrapServers();

			// All six sends have been acknowledged when the publisher returns.
			launch(address, "publish", "--lab.batch=T").close();

			try (var admin = Admin.create(Map.of(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, address));
			     var delivery = launch(address, "worker", "--lab.worker=D1", "--lab.group=delivery")) {
				awaitOffsets(admin, "delivery");
				try (var audit = launch(address, "worker", "--lab.worker=Q1", "--lab.group=audit")) {
					awaitOffsets(admin, "audit");
				}
				awaitOffsets(admin, "delivery");
			}
		}
	}

	private ConfigurableApplicationContext launch(String address, String profile, String... options) {
		var args = new ArrayList<>(List.of(options));
		args.add("--spring.profiles.active=" + profile);
		args.add("--spring.kafka.bootstrap-servers=" + address);
		args.add("--lab.topic=" + TOPIC);
		return SpringApplication.run(KafkaLabApplication.class, args.toArray(String[]::new));
	}

	private void awaitOffsets(Admin admin, String group) {
		await().atMost(Duration.ofSeconds(45)).untilAsserted(() -> {
			var offsets = admin.listConsumerGroupOffsets(group)
					.partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS);
			assertThat(offsets).hasSize(3);
			for (int p = 0; p < 3; p++) {
				var partition = new TopicPartition(TOPIC, p);
				assertThat(offsets).containsKey(partition);
				assertThat(offsets.get(partition).offset()).isEqualTo(2L);
			}
		});
	}
}
