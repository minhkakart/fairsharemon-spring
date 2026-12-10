package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import io.github.minhkakart.fairsharemon.tag.Tag;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

/**
 * The WHERE clause of the expense list, built from the filter. Each filter that is set adds one
 * condition; the ones left out add nothing, so there is no "OR :param IS NULL" in the SQL.
 */
final class ExpenseSpecifications {

	private ExpenseSpecifications() {
	}

	static Specification<Expense> matching(long userId, ExpenseFilter filter) {
		List<Specification<Expense>> conditions = new ArrayList<>();
		conditions.add((root, query, cb) -> cb.equal(root.get("userId"), userId));
		if (filter.from() != null) {
			Instant from = filter.from().toInstant();
			conditions.add((root, query, cb) -> cb.greaterThanOrEqualTo(root.<Instant>get("expenseTime"), from));
		}
		if (filter.to() != null) {
			Instant to = filter.to().toInstant();
			conditions.add((root, query, cb) -> cb.lessThanOrEqualTo(root.<Instant>get("expenseTime"), to));
		}
		if (isSet(filter.categoryUuid())) {
			conditions.add((root, query, cb) -> cb.equal(root.get("category").get("uuid"), filter.categoryUuid()));
		}
		if (isSet(filter.tagUuid())) {
			conditions.add(hasTag(filter.tagUuid()));
		}
		if (filter.settled() != null) {
			conditions.add((root, query, cb) -> cb.equal(root.get("settled"), filter.settled()));
		}
		if (isSet(filter.eventUuid())) {
			conditions.add((root, query, cb) -> cb.equal(root.get("event").get("uuid"), filter.eventUuid()));
		}
		if (Boolean.TRUE.equals(filter.looseOnly())) {
			conditions.add((root, query, cb) -> cb.isNull(root.get("event")));
		}
		return Specification.allOf(conditions);
	}

	/**
	 * EXISTS (a subquery), not a join on the main query. With one tag uuid a join would match at
	 * most one row per expense, but filtering by several tags would repeat an expense once per
	 * matching tag, in the page and in the count. EXISTS stays one row per expense either way.
	 */
	private static Specification<Expense> hasTag(String tagUuid) {
		return (root, query, cb) -> {
			Subquery<Long> tagged = query.subquery(Long.class);
			Root<Expense> expense = tagged.from(Expense.class);
			Join<Expense, Tag> tag = expense.join("tags");
			tagged.select(expense.get("id"))
					.where(cb.equal(expense, root), cb.equal(tag.get("uuid"), tagUuid));
			return cb.exists(tagged);
		};
	}

	private static boolean isSet(String value) {
		return value != null && !value.isBlank();
	}

}
