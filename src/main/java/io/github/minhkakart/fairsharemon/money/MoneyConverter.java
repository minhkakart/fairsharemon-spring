package io.github.minhkakart.fairsharemon.money;

import java.math.BigDecimal;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Stores {@link Money} in a DECIMAL column. autoApply: every Money field of every entity uses it,
 * with no annotation on the field. Reading goes through Money's constructor, so a negative or
 * fractional amount in the database fails loudly instead of entering the domain.
 */
@Converter(autoApply = true)
public class MoneyConverter implements AttributeConverter<Money, BigDecimal> {

	@Override
	public BigDecimal convertToDatabaseColumn(Money money) {
		return money == null ? null : money.amount();
	}

	@Override
	public Money convertToEntityAttribute(BigDecimal amount) {
		return amount == null ? null : new Money(amount);
	}

}
