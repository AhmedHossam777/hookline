package dev.hookline.query;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration(proxyBeanMethods = false)
public class OwnerClients {
	@Bean
	IngestionApi ingestionApi(@Value("${hookline.ingestion-url}") String origin) {
		return bind(IngestionApi.class, builder(origin).build());
	}

	@Bean
	DeliveryApi deliveryApi(@Value("${hookline.delivery-url}") String origin) {
		return bind(DeliveryApi.class, builder(origin).build());
	}

	@Bean
	SubscriptionApi subscriptionApi(@Value("${hookline.subscription-url}") String origin) {
		return bind(SubscriptionApi.class, builder(origin).build());
	}

	static RestClient.Builder builder(String origin) {
		var client = HttpClient.newBuilder()
				.connectTimeout(Duration.ofSeconds(1))
				.followRedirects(HttpClient.Redirect.NEVER)
				.build();
		var factory = new JdkClientHttpRequestFactory(client);
		factory.setReadTimeout(Duration.ofSeconds(2));
		return RestClient.builder().baseUrl(origin).requestFactory(factory);
	}

	static <T> T bind(Class<T> api, RestClient client) {
		var adapter = RestClientAdapter.create(client);
		return HttpServiceProxyFactory.builderFor(adapter).build().createClient(api);
	}
}
