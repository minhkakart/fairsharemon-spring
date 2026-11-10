package io.github.minhkakart.fairsharemon.lesson05;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;

import io.github.minhkakart.fairsharemon.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class FailFastConfigTest {

	@Configuration(proxyBeanMethods = false)
	@EnableConfigurationProperties(AppProperties.class)
	static class PropsOnly {

	}

	// Loads the real application.yaml and application-<profile>.yaml, and nothing else.
	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withInitializer(new ConfigDataApplicationContextInitializer())
			.withUserConfiguration(PropsOnly.class);

	private static String rootMessage(Throwable t) {
		while (t.getCause() != null) {
			t = t.getCause();
		}
		return t.getMessage();
	}

	@Test
	void theTestProfileStartsWithTheValuesFromTheYamlFiles() {
		runner.withPropertyValues("spring.profiles.active=test").run(context -> {
			AppProperties props = context.getBean(AppProperties.class);

			assertThat(props.businessZone()).isEqualTo(ZoneId.of("Asia/Ho_Chi_Minh"));
			assertThat(props.freeTier().maxMembers()).isEqualTo(25);
			assertThat(props.bankCallbacks().apiKey()).isEqualTo("test-only-key");
			assertThat(props.allowedOrigins()).isEmpty();
		});
	}

	@Test
	void theDevProfileAddsTheLocalFrontendOrigin() {
		runner.withPropertyValues("spring.profiles.active=dev").run(context ->
				assertThat(context.getBean(AppProperties.class).allowedOrigins())
						.isEqualTo(List.of("http://localhost:5173")));
	}

	@Test
	void aTimeZoneIdThatDoesNotExistStopsTheApp() {
		runner.withPropertyValues("spring.profiles.active=test", "app.business-zone=Asia/Hanoi").run(context -> {
			assertThat(context).hasFailed();
			assertThat(rootMessage(context.getStartupFailure())).isEqualTo("Unknown time-zone ID: Asia/Hanoi");
		});
	}

	@Test
	void aNonPositiveLimitStopsTheApp() {
		runner.withPropertyValues("spring.profiles.active=test", "app.free-tier.max-members=0").run(context -> {
			assertThat(context).hasFailed();
			assertThat(rootMessage(context.getStartupFailure()))
					.contains("freeTier.maxMembers")
					.contains("must be greater than 0");
		});
	}

	@Test
	void aMissingSecretStopsTheApp() {
		// no dev/test profile, no environment variable
		runner.run(context -> {
			assertThat(context).hasFailed();
			assertThat(rootMessage(context.getStartupFailure()))
					.contains("bankCallbacks.apiKey")
					.contains("must not be blank");
		});
	}

	@Test
	void anUnresolvedPlaceholderIsBoundAsLiteralTextAndPassesValidation() {
		// The trap: ${...} with no value does not fail. It becomes the secret.
		runner.withPropertyValues("app.bank-callbacks.api-key=${BANK_CALLBACK_API_KEY}").run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(AppProperties.class).bankCallbacks().apiKey())
					.isEqualTo("${BANK_CALLBACK_API_KEY}");
		});
	}

	@Test
	void aSecretsFileFromTheConfigTreeFillsTheSecret(@TempDir Path secrets) throws Exception {
		Files.writeString(secrets.resolve("app.bank-callbacks.api-key"), "from-a-file");

		String dir = secrets.toAbsolutePath().toString().replace('\\', '/');

		runner.withPropertyValues("spring.config.import=configtree:" + dir + "/").run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context.getBean(AppProperties.class).bankCallbacks().apiKey()).isEqualTo("from-a-file");
		});
	}

}
