package dev.hookline.ingestion;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.client.RestClientException;

@Slf4j
@Configuration(proxyBeanMethods = false)
public class DispatchRouting {

	@Bean
	@Profile("!discovery")
	DispatchClient fixedDispatch(@Value("${hookline.subscription-url}") String subscriptions,
	                             @Value("${hookline.delivery-url}") String delivery) {
		return new DispatchClient(subscriptions, delivery);
	}

	@Bean
	@Profile("discovery")
	DispatchClient discoveredDispatch(LoadBalancerClient balancer) {
		return new DispatchClient(
				() -> choose(balancer, "subscription-service"),
				() -> choose(balancer, "delivery-service"));
	}

	private static String choose(LoadBalancerClient balancer, String serviceId) {
		var instance = balancer.choose(serviceId);
		if (instance == null) {
			throw new RestClientException("No instance for " + serviceId);
		}
		String address = instance.getUri().toString();
		log.info("Selected {} at {}", serviceId, address);
		return address;
	}
}
