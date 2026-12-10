package io.github.minhkakart.fairsharemon.expense;

import jakarta.validation.constraints.NotNull;

public record SetSettledRequest(@NotNull Boolean isSettled) {
}
