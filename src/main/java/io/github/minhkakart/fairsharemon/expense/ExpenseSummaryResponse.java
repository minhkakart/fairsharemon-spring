package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;
import java.util.List;

import io.github.minhkakart.fairsharemon.category.CategoryResponse;
import io.github.minhkakart.fairsharemon.member.MemberResponse;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.Tag;

/**
 * One row of the expense list. The event fields are part of the contract and stay null until
 * events arrive (lesson 18).
 */
public record ExpenseSummaryResponse(
		String uuid,
		String name,
		Instant expenseTime,
		Money total,
		CategoryResponse category,
		MemberResponse payer,
		boolean isSettled,
		Instant settledAt,
		List<String> tagNames,
		int shareCount,
		String eventUuid,
		String eventName,
		Boolean eventIsClosed,
		Instant createdAt) {

	public static ExpenseSummaryResponse from(Expense expense) {
		return new ExpenseSummaryResponse(expense.getUuid(), expense.getName(), expense.getExpenseTime(),
				expense.total(), CategoryResponse.from(expense.getCategory()), MemberResponse.from(expense.getPayer()),
				expense.isSettled(), expense.getSettledAt(),
				expense.getTags().stream().map(Tag::getName).sorted(String.CASE_INSENSITIVE_ORDER).toList(),
				expense.getShares().size(), null, null, null, expense.getCreatedAt());
	}

}
