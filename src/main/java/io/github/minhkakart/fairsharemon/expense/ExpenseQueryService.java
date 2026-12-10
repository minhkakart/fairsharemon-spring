package io.github.minhkakart.fairsharemon.expense;

import java.util.List;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads expenses and turns them into responses. The mapping happens here, inside the
 * transaction, because it touches lazy relations: with spring.jpa.open-in-view=false there is no
 * persistence context left once this method returns, and touching them then would throw
 * LazyInitializationException.
 */
@Service
@Transactional(readOnly = true)
public class ExpenseQueryService {

	private final ExpenseRepository expenses;

	private final CurrentUser currentUser;

	public ExpenseQueryService(ExpenseRepository expenses, CurrentUser currentUser) {
		this.expenses = expenses;
		this.currentUser = currentUser;
	}

	/** Newest first. Filters and paging come in lesson 16. */
	public List<ExpenseSummaryResponse> list() {
		return expenses.findWithPayerAndCategoryByUserIdOrderByExpenseTimeDesc(currentUser.id()).stream()
				.map(ExpenseSummaryResponse::from)
				.toList();
	}

	public ExpenseResponse get(String uuid) {
		return expenses.findByUuidAndUserId(uuid, currentUser.id())
				.map(ExpenseResponse::from)
				.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_NOT_FOUND));
	}

}
