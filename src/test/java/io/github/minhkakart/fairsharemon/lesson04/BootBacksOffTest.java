package io.github.minhkakart.fairsharemon.lesson04;

import io.github.minhkakart.fairsharemon.json.MoneyJsonModule;
import io.github.minhkakart.fairsharemon.money.Money;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.condition.ConditionEvaluationReport;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class BootBacksOffTest {

	record ExpenseLine(String note, Money price) {
	}

	// Boot's Jackson auto-configuration only, plus our Money module and one spring.jackson.* property.
	private final ApplicationContextRunner runner = new ApplicationContextRunner()
			.withConfiguration(AutoConfigurations.of(JacksonAutoConfiguration.class))
			.withUserConfiguration(MoneyJsonModule.class)
			.withPropertyValues("spring.jackson.default-property-inclusion=non_null");

	@Test
	void bootsMapperAppliesPropertiesAndModuleBeans() {
		runner.run(context -> {
			JsonMapper mapper = context.getBean(JsonMapper.class);

			assertThat(context).hasBean("jacksonJsonMapper");
			// null note left out (property), price written as a bare number (Module bean)
			assertThat(mapper.writeValueAsString(new ExpenseLine(null, Money.of(50_000))))
					.isEqualTo("{\"price\":50000}");
		});
	}

	@Test
	void definingYourOwnJsonMapperSilentlyDropsAllOfThat() {
		runner.withUserConfiguration(OwnMapperConfig.class).run(context -> {
			JsonMapper mapper = context.getBean(JsonMapper.class);

			// Boot's bean is gone and nothing failed to start
			assertThat(context).doesNotHaveBean("jacksonJsonMapper");
			assertThat(context).hasSingleBean(JsonMapper.class);
			// the inclusion property and the Module bean are both ignored
			assertThat(mapper.writeValueAsString(new ExpenseLine(null, Money.of(50_000))))
					.isEqualTo("{\"note\":null,\"price\":{\"amount\":50000}}");
		});
	}

	@Test
	void theConditionReportSaysWhyBootBackedOff() {
		runner.withUserConfiguration(OwnMapperConfig.class).run(context -> {
			var report = ConditionEvaluationReport.get(context.getSourceApplicationContext().getBeanFactory());
			var outcome = report.getConditionAndOutcomesBySource()
					.get(JacksonAutoConfiguration.class.getName() + "#jacksonJsonMapper");

			assertThat(outcome).isNotNull();
			assertThat(outcome.isFullMatch()).isFalse();
			var message = outcome.iterator().next().getOutcome().getMessage();
			assertThat(message).contains("@ConditionalOnMissingBean").contains("jsonMapper");
		});
	}

	@Test
	void aCustomizerKeepsEverythingBootDoes() {
		runner.withUserConfiguration(CustomizerConfig.class).run(context -> {
			JsonMapper mapper = context.getBean(JsonMapper.class);

			assertThat(context).hasBean("jacksonJsonMapper");
			assertThat(mapper.writeValueAsString(new ExpenseLine(null, Money.of(50_000))))
					.isEqualTo("{\"price\":50000}");
			assertThat(mapper.isEnabled(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)).isTrue();
		});
	}

	@Configuration(proxyBeanMethods = false)
	static class OwnMapperConfig {

		@Bean
		JsonMapper jsonMapper() {
			return JsonMapper.builder().build();
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class CustomizerConfig {

		@Bean
		JsonMapperBuilderCustomizer failOnNullPrimitives() {
			return builder -> builder.enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);
		}

	}

}
