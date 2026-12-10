package io.github.minhkakart.fairsharemon.expense;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The words between "find" and "By" are only a description for Spring Data, so the two list
 * methods run the same WHERE and ORDER BY. The difference is the @EntityGraph: it makes the payer
 * and the category part of the main query (a LEFT JOIN) instead of one extra SELECT per expense.
 * The collections, shares and tags, are loaded in batches (hibernate.default_batch_fetch_size).
 */
public interface ExpenseRepository extends JpaRepository<Expense, Long> {

	/** Lesson 14's first version: one query here, then more for every expense that is touched. */
	List<Expense> findByUserIdOrderByExpenseTimeDesc(Long userId);

	@EntityGraph(attributePaths = {"payer", "category"})
	List<Expense> findWithPayerAndCategoryByUserIdOrderByExpenseTimeDesc(Long userId);

	@EntityGraph(attributePaths = {"payer", "category"})
	Optional<Expense> findByUuidAndUserId(String uuid, Long userId);

}
