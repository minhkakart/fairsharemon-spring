package io.github.minhkakart.fairsharemon.event;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;

public interface EventRepository extends JpaRepository<Event, Long> {

	Optional<Event> findByUuidAndUserId(String uuid, Long userId);

	List<Event> findByUserIdOrderByStartDateDescCreatedAtDesc(Long userId);

	List<Event> findByUserIdAndClosedOrderByStartDateDescCreatedAtDesc(Long userId, boolean closed);

	/**
	 * SELECT ... FOR UPDATE WAIT 3. The row stays locked until this transaction ends: a close of the
	 * same event waits for it, and this read sees the latest committed state, not the transaction's
	 * snapshot. A lock not granted within 3 s fails (409) instead of waiting MariaDB's default 50 s.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
	@Query("select e from Event e where e.id = :id")
	Optional<Event> lockById(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "3000"))
	@Query("select e from Event e where e.uuid = :uuid and e.userId = :userId")
	Optional<Event> lockByUuidAndUserId(String uuid, Long userId);

	/** Per event: how many expenses, and the sum of their shares. One query for the whole list. */
	@Query(nativeQuery = true, value = """
			SELECT e.event_id AS eventId, COUNT(DISTINCT e.id) AS expenseCount,
			       COALESCE(SUM(s.amount), 0) AS totalAdvanced
			FROM expenses e LEFT JOIN shares s ON s.expense_id = e.id
			WHERE e.user_id = :userId AND e.event_id IS NOT NULL
			GROUP BY e.event_id""")
	List<EventTotals> totalsByUser(Long userId);

	interface EventTotals {

		Long getEventId();

		Long getExpenseCount();

		BigDecimal getTotalAdvanced();

	}

}
