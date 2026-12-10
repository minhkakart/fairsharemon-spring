package io.github.minhkakart.fairsharemon.expense;

import java.net.URI;
import java.util.List;

import io.github.minhkakart.fairsharemon.api.PagedResult;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v{version}/expenses")
public class ExpenseController {

	private final ExpenseQueryService queries;

	private final ExpenseService expenses;

	public ExpenseController(ExpenseQueryService queries, ExpenseService expenses) {
		this.queries = queries;
		this.expenses = expenses;
	}

	// The whole filtered list, newest first: what the web client reads.
	@GetMapping
	public List<ExpenseSummaryResponse> list(ExpenseFilter filter) {
		return queries.list(filter);
	}

	// The same filters, one page at a time. A sort outside the whitelist, a page below 1 or a
	// pageSize above 50: 400 with code 1001, before any query runs.
	@GetMapping("/paged")
	public PagedResult<ExpenseSummaryResponse> page(ExpenseFilter filter, @Valid PageQuery query) {
		return queries.page(filter, query);
	}

	// An unknown uuid, or another user's expense: 404 with code 6000.
	@GetMapping("/{uuid}")
	public ExpenseResponse get(@PathVariable String uuid) {
		return queries.get(uuid);
	}

	// The expense and all its shares in one request, saved in one transaction.
	@PostMapping
	@ApiResponse(responseCode = "201", description = "Created; Location points to the new expense")
	public ResponseEntity<ExpenseResponse> create(@Valid @RequestBody CreateExpenseRequest request) {
		ExpenseResponse created = expenses.create(request);
		return ResponseEntity.created(URI.create("/api/v1/expenses/" + created.uuid())).body(created);
	}

	@DeleteMapping("/{uuid}")
	@ApiResponse(responseCode = "204", description = "Deleted, with its shares")
	public ResponseEntity<Void> delete(@PathVariable String uuid) {
		expenses.delete(uuid);
		return ResponseEntity.noContent().build();
	}

	// Into an event, or to another one. A closed event on either side: 9001. Outside its dates: 9002.
	@PutMapping("/{uuid}/event")
	public ExpenseResponse assignEvent(@PathVariable String uuid, @Valid @RequestBody AssignEventRequest request) {
		return expenses.assignEvent(uuid, request.eventUuid());
	}

	@DeleteMapping("/{uuid}/event")
	@ApiResponse(responseCode = "204", description = "The expense is no longer in an event")
	public ResponseEntity<Void> removeEvent(@PathVariable String uuid) {
		expenses.removeEvent(uuid);
		return ResponseEntity.noContent().build();
	}

	// Allowed in a closed event too.
	@PutMapping("/{uuid}/settled")
	@ApiResponse(responseCode = "204", description = "Updated")
	public ResponseEntity<Void> setSettled(@PathVariable String uuid, @Valid @RequestBody SetSettledRequest request) {
		expenses.setSettled(uuid, request.isSettled());
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/{uuid}/shares")
	@ApiResponse(responseCode = "201", description = "Created")
	public ResponseEntity<ShareResponse> addShare(@PathVariable String uuid,
			@Valid @RequestBody CreateShareInput request) {
		ShareResponse created = expenses.addShare(uuid, request);
		return ResponseEntity.created(URI.create("/api/v1/expenses/" + uuid + "/shares/" + created.uuid()))
				.body(created);
	}

	@PutMapping("/{uuid}/shares/{shareUuid}")
	public ShareResponse updateShare(@PathVariable String uuid, @PathVariable String shareUuid,
			@Valid @RequestBody CreateShareInput request) {
		return expenses.updateShare(uuid, shareUuid, request);
	}

	// The owner's share can't be removed: 400 with code 7002.
	@DeleteMapping("/{uuid}/shares/{shareUuid}")
	@ApiResponse(responseCode = "204", description = "Deleted")
	public ResponseEntity<Void> deleteShare(@PathVariable String uuid, @PathVariable String shareUuid) {
		expenses.deleteShare(uuid, shareUuid);
		return ResponseEntity.noContent().build();
	}

}
