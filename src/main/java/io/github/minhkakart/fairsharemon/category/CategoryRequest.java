package io.github.minhkakart.fairsharemon.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The body of POST and PUT /categories: the same three fields. */
public record CategoryRequest(
		@NotBlank @Size(max = 100) String name,
		@NotNull @Pattern(regexp = "#[0-9A-Fa-f]{6}") String color,
		@Size(max = 50) String icon) {
}
