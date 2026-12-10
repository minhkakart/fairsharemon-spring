package io.github.minhkakart.fairsharemon.event;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.money.Money;

/** Used for the list and for one event: the reference API's two shapes have the same fields but description. */
public record EventResponse(
		String uuid,
		String name,
		String description,
		Instant startDate,
		Instant endDate,
		boolean isClosed,
		Instant closedAt,
		long expenseCount,
		Money totalAdvanced,
		Instant createdAt,
		Instant updatedAt) {

	static EventResponse from(Event event, long expenseCount, Money totalAdvanced) {
		return new EventResponse(event.getUuid(), event.getName(), event.getDescription(), event.getStartDate(),
				event.getEndDate(), event.isClosed(), event.getClosedAt(), expenseCount, totalAdvanced,
				event.getCreatedAt(), event.getUpdatedAt());
	}

}
