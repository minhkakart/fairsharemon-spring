package io.github.minhkakart.fairsharemon.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public record Money(BigDecimal amount) {

    public static final Money ZERO = new Money(BigDecimal.ZERO);

    public Money {
        Objects.requireNonNull(amount, "amount");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must be >= 0");
        }
        // VND has no minor unit: 2.00 -> 2, 1.5 -> ArithmeticException
        amount = amount.setScale(0, RoundingMode.UNNECESSARY);
    }

    /**
     * True exactly when {@code new Money(amount)} would succeed: not null, not negative, and no
     * fraction of a dong once trailing zeros are dropped (so 50000.00 is fine, 50000.5 is not).
     */
    public static boolean isValidAmount(BigDecimal amount) {
        return amount != null && amount.signum() >= 0 && amount.stripTrailingZeros().scale() <= 0;
    }

    public static Money of(long dong) {
        return new Money(BigDecimal.valueOf(dong));
    }

    public Money plus(Money other) {
        return new Money(amount.add(other.amount));
    }
}
