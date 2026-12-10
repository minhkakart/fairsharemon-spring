package io.github.minhkakart.fairsharemon.event;

import java.util.Map;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

/**
 * The closed-event rule, made safe against a close running at the same time.
 *
 * Every write to an expense that belongs to an event locks the event's row first (SELECT ... FOR
 * UPDATE) and keeps the lock until it commits. A close of the same event locks the same row, so
 * the two run one after the other: either the write commits first and the close includes it, or
 * the close commits first and the write sees "closed" and stops.
 *
 * If the event changed after this transaction first read it (another transaction closed it in
 * between), MariaDB 11.7 refuses the locking read: "Record has changed since last read"
 * (innodb_snapshot_isolation). The API answers 409, and a retry sees the closed event.
 *
 * @Repository, not @Component: Spring translates the persistence exceptions of a repository, so a
 * lock that times out arrives as PessimisticLockingFailureException, which the API answers with 409.
 */
@Repository
public class EventLocks {

	private static final Map<String, Object> WAIT_3_SECONDS = Map.of("jakarta.persistence.lock.timeout", 3000);

	@PersistenceContext
	private EntityManager entityManager;

	/** Locks the event's row and re-reads it. */
	public Event lock(Event event) {
		entityManager.refresh(event, LockModeType.PESSIMISTIC_WRITE, WAIT_3_SECONDS);
		return event;
	}

	/** Locks it, then refuses if it is closed. A loose expense (no event) passes. */
	public void requireOpen(Event event) {
		if (event != null && lock(event).isClosed()) {
			throw new AppException(ErrorCode.EVENT_CLOSED);
		}
	}

}
