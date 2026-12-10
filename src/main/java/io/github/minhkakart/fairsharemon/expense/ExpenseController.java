package io.github.minhkakart.fairsharemon.expense;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v{version}/expenses")
public class ExpenseController {

	private final ExpenseQueryService queries;

	public ExpenseController(ExpenseQueryService queries) {
		this.queries = queries;
	}

	@GetMapping
	public List<ExpenseSummaryResponse> list() {
		return queries.list();
	}

	// An unknown uuid, or another user's expense: 404 with code 6000.
	@GetMapping("/{uuid}")
	public ExpenseResponse get(@PathVariable String uuid) {
		return queries.get(uuid);
	}

}
