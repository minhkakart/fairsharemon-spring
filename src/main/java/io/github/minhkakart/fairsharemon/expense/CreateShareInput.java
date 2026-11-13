package io.github.minhkakart.fairsharemon.expense;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * One member's part of an expense. The amount is a BigDecimal, not Money: a bad amount should be
 * reported as a field error on this request, not as a JSON parse failure. The service turns it
 * into Money once it has passed @VndAmount.
 */
public record CreateShareInput(
		@NotBlank String memberUuid,
		@NotNull @VndAmount BigDecimal amount,
		@Size(max = 500) String note) {
}
