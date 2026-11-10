package io.github.minhkakart.fairsharemon.config;

import java.time.ZoneId;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Everything under "app." in application*.yaml. Bound once at startup; if a value is
 * missing, malformed or invalid, the application does not start.
 */
@ConfigurationProperties("app")
@Validated
public record AppProperties(
		@NotNull ZoneId businessZone,
		List<String> allowedOrigins,
		@Valid @NotNull FreeTier freeTier,
		@Valid @NotNull BankCallbacks bankCallbacks) {

	public AppProperties {
		allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
	}

	public record FreeTier(
			@Positive int maxMembers,
			@Positive int maxOpenEvents,
			@Positive int maxExpensesPerMonth) {
	}

	public record BankCallbacks(
			@NotBlank String apiKey,
			@NotBlank String codePrefix) {
	}

}
