package io.github.minhkakart.fairsharemon.expense;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class DistinctMembersValidator implements ConstraintValidator<DistinctMembers, List<CreateShareInput>> {

	@Override
	public boolean isValid(List<CreateShareInput> shares, ConstraintValidatorContext context) {
		if (shares == null) {
			return true; // an absent list is allowed; @NotNull would say otherwise
		}
		Set<String> seen = new HashSet<>();
		return shares.stream()
				.filter(Objects::nonNull)
				.map(CreateShareInput::memberUuid)
				.filter(Objects::nonNull)
				.allMatch(seen::add);
	}

}
