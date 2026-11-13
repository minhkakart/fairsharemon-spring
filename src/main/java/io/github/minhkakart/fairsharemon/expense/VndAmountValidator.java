package io.github.minhkakart.fairsharemon.expense;

import java.math.BigDecimal;

import io.github.minhkakart.fairsharemon.money.Money;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Asks Money's own question, so the request and the domain type can't disagree. */
public class VndAmountValidator implements ConstraintValidator<VndAmount, BigDecimal> {

	@Override
	public boolean isValid(BigDecimal amount, ConstraintValidatorContext context) {
		return amount == null || Money.isValidAmount(amount);
	}

}
