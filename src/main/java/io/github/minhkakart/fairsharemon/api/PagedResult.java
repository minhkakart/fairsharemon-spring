package io.github.minhkakart.fairsharemon.api;

import java.util.List;

import org.springframework.data.domain.Page;

/**
 * One page of a list. page starts at 1. Spring Data's Page starts at 0 and has many more fields
 * (pageable, sort, first, last, empty...), so it is never serialized as it is.
 */
public record PagedResult<T>(List<T> items, int page, int pageSize, long totalCount, int totalPages) {

	public static <T> PagedResult<T> of(Page<T> page) {
		return new PagedResult<>(page.getContent(), page.getNumber() + 1, page.getSize(), page.getTotalElements(),
				page.getTotalPages());
	}

}
