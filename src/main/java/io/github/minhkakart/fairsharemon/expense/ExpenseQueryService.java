package io.github.minhkakart.fairsharemon.expense;

import java.util.List;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.api.PagedResult;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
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

	private static final Sort NEWEST_FIRST = Sort.by(Direction.DESC, "expenseTime").and(Sort.by(Direction.DESC, "id"));

	private final ExpenseRepository expenses;

	private final CurrentUser currentUser;

	public ExpenseQueryService(ExpenseRepository expenses, CurrentUser currentUser) {
		this.expenses = expenses;
		this.currentUser = currentUser;
	}

	/** Every matching expense, newest first. */
	public List<ExpenseSummaryResponse> list(ExpenseFilter filter) {
		return expenses.findAll(ExpenseSpecifications.matching(currentUser.id(), filter), NEWEST_FIRST).stream()
				.map(ExpenseSummaryResponse::from)
				.toList();
	}

	/** One page of the matching expenses: the page's rows, then a COUNT(*) for the totals. */
	public PagedResult<ExpenseSummaryResponse> page(ExpenseFilter filter, PageQuery query) {
		return PagedResult.of(expenses.findAll(ExpenseSpecifications.matching(currentUser.id(), filter),
				query.toPageable()).map(ExpenseSummaryResponse::from));
	}

	public ExpenseResponse get(String uuid) {
		return expenses.findByUuidAndUserId(uuid, currentUser.id())
				.map(ExpenseResponse::from)
				.orElseThrow(() -> new AppException(ErrorCode.EXPENSE_NOT_FOUND));
	}

}
