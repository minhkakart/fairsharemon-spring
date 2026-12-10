package io.github.minhkakart.fairsharemon.category;

import java.time.Instant;

public record CategoryResponse(
		String uuid,
		String name,
		String color,
		String icon,
		boolean isDefault,
		boolean isDeleted,
		Instant createdAt) {

	public static CategoryResponse from(Category category) {
		return new CategoryResponse(category.getUuid(), category.getName(), category.getColor(), category.getIcon(),
				category.isDefaultCategory(), category.isDeleted(), category.getCreatedAt());
	}

}
