package io.github.minhkakart.fairsharemon.expense;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

import io.github.minhkakart.fairsharemon.category.CategoryResponse;
import io.github.minhkakart.fairsharemon.member.MemberResponse;
import io.github.minhkakart.fairsharemon.money.Money;
import io.github.minhkakart.fairsharemon.tag.TagResponse;

/** One expense in full: shares with their members, and tags. */
public record ExpenseResponse(
		String uuid,
		String name,
		String description,
		Instant expenseTime,
		Money total,
		CategoryResponse category,
		MemberResponse payer,
		boolean isSettled,
		Instant settledAt,
		List<ShareResponse> shares,
		List<TagResponse> tags,
		String eventUuid,
		String eventName,
		Boolean eventIsClosed,
		Instant createdAt) {

	public static ExpenseResponse from(Expense expense) {
		return new ExpenseResponse(expense.getUuid(), expense.getName(), expense.getDescription(),
				expense.getExpenseTime(), expense.total(), CategoryResponse.from(expense.getCategory()),
				MemberResponse.from(expense.getPayer()), expense.isSettled(), expense.getSettledAt(),
				expense.getShares().stream().map(ShareResponse::from).toList(),
				expense.getTags().stream().map(TagResponse::from)
						.sorted(Comparator.comparing(TagResponse::name, String.CASE_INSENSITIVE_ORDER)).toList(),
				ExpenseSummaryResponse.eventUuid(expense), ExpenseSummaryResponse.eventName(expense),
				ExpenseSummaryResponse.eventIsClosed(expense), expense.getCreatedAt());
	}

}
