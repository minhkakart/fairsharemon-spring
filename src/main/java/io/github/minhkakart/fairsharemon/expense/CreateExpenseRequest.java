package io.github.minhkakart.fairsharemon.expense;

import java.time.OffsetDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * A new expense and its shares, sent in one request. The endpoint arrives with the database;
 * this lesson only fixes what a well-formed request looks like.
 *
 * Checked here: the shape of the data. Checked in the service, later: anything that needs to
 * look something up, such as "every member belongs to this ledger" or "the event is still open".
 */
public record CreateExpenseRequest(
		@NotBlank @Size(max = 200) String name,
		@Size(max = 1000) String description,
		@NotNull OffsetDateTime expenseTime,
		String payerMemberUuid,
		String categoryUuid,
		List<String> tagUuids,
		@DistinctMembers List<@Valid @NotNull CreateShareInput> shares,
		String eventUuid) {
}
