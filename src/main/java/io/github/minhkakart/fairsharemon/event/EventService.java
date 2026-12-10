package io.github.minhkakart.fairsharemon.event;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.event.EventRepository.EventTotals;
import io.github.minhkakart.fairsharemon.expense.ExpenseRepository;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EventService {

	private final EventRepository events;

	private final ExpenseRepository expenses;

	private final EventLocks locks;

	private final CurrentUser currentUser;

	private final Clock clock;

	public EventService(EventRepository events, ExpenseRepository expenses, EventLocks locks, CurrentUser currentUser,
			Clock clock) {
		this.events = events;
		this.expenses = expenses;
		this.locks = locks;
		this.currentUser = currentUser;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<EventResponse> list(Boolean closed) {
		long userId = currentUser.id();
		List<Event> found = closed == null ? events.findByUserIdOrderByStartDateDescCreatedAtDesc(userId)
				: events.findByUserIdAndClosedOrderByStartDateDescCreatedAtDesc(userId, closed);
		Map<Long, EventTotals> totals = events.totalsByUser(userId).stream()
				.collect(Collectors.toMap(EventTotals::getEventId, Function.identity()));
		return found.stream().map(event -> response(event, totals.get(event.getId()))).toList();
	}

	@Transactional(readOnly = true)
	public EventResponse get(String uuid) {
		Event event = find(uuid);
		return response(event, events.totalsByUser(event.getUserId()).stream()
				.filter(t -> t.getEventId().equals(event.getId())).findFirst().orElse(null));
	}

	public EventResponse create(EventRequest request) {
		Instant start = request.startDate().toInstant();
		Instant end = request.endDate().toInstant();
		requireRange(start, end);
		Event event = new Event(currentUser.id(), request.name().strip(), clean(request.description()), start, end,
				clock.instant());
		return response(events.save(event), null);
	}

	/**
	 * No lock here, only @Version: two edits that read the same version can't both commit; the
	 * second one's UPDATE matches no row, and the client gets 409 instead of overwriting the first.
	 */
	public EventResponse update(String uuid, EventRequest request) {
		Event event = find(uuid);
		if (event.isClosed()) {
			throw new AppException(ErrorCode.EVENT_CLOSED);
		}
		Instant start = request.startDate().toInstant();
		Instant end = request.endDate().toInstant();
		requireRange(start, end);
		if (expenses.anyOutside(event, start, end)) {
			throw new AppException(ErrorCode.EVENT_RANGE_EXCLUDES_ASSIGNED_EXPENSES);
		}
		event.change(request.name().strip(), clean(request.description()), start, end);
		return get(event);
	}

	/**
	 * One-way. The event's row is locked first, so a write to one of its expenses that is still
	 * running finishes before the close, and none can start after it (EventLocks).
	 */
	public EventResponse close(String uuid) {
		Event event = locks.lock(find(uuid));
		if (event.isClosed()) {
			throw new AppException(ErrorCode.EVENT_CLOSED);
		}
		event.close(clock.instant());
		return get(event);
	}

	/** Open events only. The expenses stay, without an event. */
	public void delete(String uuid) {
		Event event = locks.lock(find(uuid));
		if (event.isClosed()) {
			throw new AppException(ErrorCode.EVENT_CLOSED);
		}
		expenses.removeFromEvent(event);
		events.deleteById(event.getId()); // by id: the clear above detached the event
	}

	private EventResponse get(Event event) {
		events.flush();
		return get(event.getUuid());
	}

	private Event find(String uuid) {
		return events.findByUuidAndUserId(uuid, currentUser.id())
				.orElseThrow(() -> new AppException(ErrorCode.EVENT_NOT_FOUND));
	}

	private static EventResponse response(Event event, EventTotals totals) {
		return totals == null ? EventResponse.from(event, 0, Money.ZERO)
				: EventResponse.from(event, totals.getExpenseCount(), new Money(totals.getTotalAdvanced()));
	}

	private static void requireRange(Instant start, Instant end) {
		if (end.isBefore(start)) {
			throw new AppException(ErrorCode.VALIDATION_FAILED);
		}
	}

	private static String clean(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
