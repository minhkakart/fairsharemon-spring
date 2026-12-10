package io.github.minhkakart.fairsharemon.expense;

import jakarta.validation.constraints.NotBlank;

public record AssignEventRequest(@NotBlank String eventUuid) {
}
