package io.github.minhkakart.fairsharemon.event;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The body of POST and PUT /events. */
public record EventRequest(
		@NotBlank @Size(max = 200) String name,
		@Size(max = 1000) String description,
		@NotNull OffsetDateTime startDate,
		@NotNull OffsetDateTime endDate) {
}
