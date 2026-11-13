package io.github.minhkakart.fairsharemon.expense;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/** No member may appear twice in the same list of shares. */
@Documented
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = DistinctMembersValidator.class)
public @interface DistinctMembers {

	String message() default "each member can have only one share";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
