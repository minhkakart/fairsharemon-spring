package io.github.minhkakart.fairsharemon.expense;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * The words between "find" and "By" are only a description for Spring Data, so the two list
 * methods run the same WHERE and ORDER BY. The difference is the @EntityGraph: it makes the payer
 * and the category part of the main query (a LEFT JOIN) instead of one extra SELECT per expense.
 * The collections, shares and tags, are loaded in batches (hibernate.default_batch_fetch_size).
 *
 * JpaSpecificationExecutor adds findAll(Specification, ...) for the filtered list (lesson 16).
 * Two of them are declared again here only to put the same entity graph on them.
 */
public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

	/** Lesson 14's first version: one query here, then more for every expense that is touched. */
	List<Expense> findByUserIdOrderByExpenseTimeDesc(Long userId);

	@EntityGraph(attributePaths = {"payer", "category"})
	List<Expense> findWithPayerAndCategoryByUserIdOrderByExpenseTimeDesc(Long userId);

	@EntityGraph(attributePaths = {"payer", "category"})
	Optional<Expense> findByUuidAndUserId(String uuid, Long userId);

	@Override
	@EntityGraph(attributePaths = {"payer", "category"})
	List<Expense> findAll(Specification<Expense> spec, Sort sort);

	@Override
	@EntityGraph(attributePaths = {"payer", "category"})
	Page<Expense> findAll(Specification<Expense> spec, Pageable pageable);

}
