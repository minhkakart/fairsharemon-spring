package io.github.minhkakart.fairsharemon.tag;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The body of POST and PUT /tags. */
public record TagRequest(@NotBlank @Size(max = 100) String name) {
}
