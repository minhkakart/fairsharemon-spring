package io.github.minhkakart.fairsharemon.expense;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;

/**
 * Paging parameters, checked before any query runs. page starts at 1, like the response. The
 * sort pattern is the whitelist: a field the client may sort by, then optionally ",asc" or
 * ",desc". Anything else is a 400, not a query.
 *
 * pageSize stops at 50, the batch fetch size, so the shares and tags of a page are always one
 * SELECT each (lesson 14).
 */
public record PageQuery(
		@Min(1) Integer page,
		@Min(1) @Max(50) Integer pageSize,
		@Pattern(regexp = "(expenseTime|name|createdAt)(,(asc|desc))?") String sort) {

	static final int DEFAULT_PAGE_SIZE = 20;

	Pageable toPageable() {
		String[] parts = (sort == null ? "expenseTime,desc" : sort).split(",");
		Direction direction = parts.length > 1 ? Direction.fromString(parts[1]) : Direction.ASC;
		// id last: rows with the same expenseTime always come in the same order, so a row can't
		// move from one page to the next between two requests.
		Sort order = Sort.by(direction, parts[0]).and(Sort.by(Direction.DESC, "id"));
		return PageRequest.of((page == null ? 1 : page) - 1, pageSize == null ? DEFAULT_PAGE_SIZE : pageSize, order);
	}

}
