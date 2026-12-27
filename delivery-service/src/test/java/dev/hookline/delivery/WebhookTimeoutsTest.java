package dev.hookline.delivery;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class WebhookTimeoutsTest {
	@TestConfiguration(proxyBeanMethods = false)
	@EnableConfigurationProperties(WebhookTimeouts.class)
	static class BindingOnly {}

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(RefreshAutoConfiguration.class))
			.withInitializer(new ConfigDataApplicationContextInitializer())
			.withUserConfiguration(BindingOnly.class)
			.withPropertyValues("spring.config.location=classpath:/application.properties");

	@Test
	void baseFilePreservesTheOriginalTimeouts() {
		runner.withPropertyValues("spring.profiles.active=default").run(context -> {
			assertThat(context).hasNotFailed();
			var settings = context.getBean(WebhookTimeouts.class);
			assertThat(settings.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
			assertThat(settings.readTimeout()).isEqualTo(Duration.ofSeconds(3));
		});
	}

	@Test
	void tightChangesOnlyTheReadTimeout() {
		runner.withPropertyValues("spring.profiles.active=tight").run(context -> {
			assertThat(context).hasNotFailed();
			var settings = context.getBean(WebhookTimeouts.class);
			assertThat(settings.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
			assertThat(settings.readTimeout()).isEqualTo(Duration.ofMillis(250));
		});
	}

	@Test
	void explicitSettingBeatsTheProfile() {
		runner.withPropertyValues("spring.profiles.active=tight",
				"hookline.webhook.read-timeout=2s").run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(WebhookTimeouts.class).readTimeout()).isEqualTo(Duration.ofSeconds(2));
		});
	}

	@Test
	void zeroCannotDisableTheTimeout() {
		runner.withPropertyValues("hookline.webhook.read-timeout=0ms").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure())
					.hasRootCauseMessage("hookline.webhook.read-timeout must be at least 1ms");
		});
	}

	@Test
	void typoUnderOurPrefixFailsBinding() {
		runner.withPropertyValues("hookline.webhook.read-timout=1s").run(context -> {
			assertThat(context).hasFailed();
			assertThat(context.getStartupFailure()).hasStackTraceContaining("hookline.webhook.read-timout");
		});
	}
}
