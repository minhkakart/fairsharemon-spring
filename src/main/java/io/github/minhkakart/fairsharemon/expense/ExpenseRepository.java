package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import io.github.minhkakart.fairsharemon.event.Event;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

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

	@EntityGraph(attributePaths = {"payer", "category", "event"})
	List<Expense> findWithPayerAndCategoryByUserIdOrderByExpenseTimeDesc(Long userId);

	@EntityGraph(attributePaths = {"payer", "category", "event"})
	Optional<Expense> findByUuidAndUserId(String uuid, Long userId);

	/**
	 * Lesson 18: before an event is deleted. The database would set event_id to NULL by itself (ON
	 * DELETE SET NULL), but an expense already in the persistence context would still point at the
	 * deleted event, and the flush would fail. flush and clear keep the two in step.
	 */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update Expense e set e.event = null where e.event = :event")
	int removeFromEvent(Event event);

	/** Lesson 18: would the event's new dates leave one of its expenses outside? */
	@Query("select count(e) > 0 from Expense e where e.event = :event and (e.expenseTime < :start or e.expenseTime > :end)")
	boolean anyOutside(Event event, Instant start, Instant end);

	@Override
	@EntityGraph(attributePaths = {"payer", "category", "event"})
	List<Expense> findAll(Specification<Expense> spec, Sort sort);

	@Override
	@EntityGraph(attributePaths = {"payer", "category", "event"})
	Page<Expense> findAll(Specification<Expense> spec, Pageable pageable);

}
