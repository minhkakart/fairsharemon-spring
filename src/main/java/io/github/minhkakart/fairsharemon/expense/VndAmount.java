package io.github.minhkakart.fairsharemon.expense;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * A BigDecimal that Money would accept: not negative, and a whole number of dong. 50000.00 passes
 * (unlike @Digits(fraction = 0)), 50000.5 does not. Null passes; add @NotNull when it's required.
 */
@Documented
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.TYPE_USE })
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = VndAmountValidator.class)
public @interface VndAmount {

	String message() default "must be a whole number of dong, 0 or more";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
