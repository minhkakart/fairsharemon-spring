package io.github.minhkakart.fairsharemon.expense;

import java.time.OffsetDateTime;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;

/**
 * The query parameters of the expense list. Every one is optional, and the ones given are
 * combined with AND. from and to are inclusive, ISO date-times with an offset:
 * 2026-12-01T00:00:00+07:00 (URL-encoded, the "+" is %2B).
 */
public record ExpenseFilter(
		@DateTimeFormat(iso = ISO.DATE_TIME) OffsetDateTime from,
		@DateTimeFormat(iso = ISO.DATE_TIME) OffsetDateTime to,
		String categoryUuid,
		String tagUuid,
		Boolean settled,
		String eventUuid,
		Boolean looseOnly) {

	public static final ExpenseFilter NONE = new ExpenseFilter(null, null, null, null, null, null, null);

}
