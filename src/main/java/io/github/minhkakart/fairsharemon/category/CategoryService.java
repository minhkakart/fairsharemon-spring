package io.github.minhkakart.fairsharemon.category;

import java.time.Clock;
import java.util.List;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CategoryService {

	private final CategoryRepository categories;

	private final CurrentUser currentUser;

	private final Clock clock;

	public CategoryService(CategoryRepository categories, CurrentUser currentUser, Clock clock) {
		this.categories = categories;
		this.currentUser = currentUser;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<Category> list(boolean includeDeleted) {
		long userId = currentUser.id();
		return includeDeleted ? categories.findByUserIdOrderByDefaultCategoryDescNameAsc(userId)
				: categories.findByUserIdAndDeletedFalseOrderByDefaultCategoryDescNameAsc(userId);
	}

	/** Deleted categories are still found here: old expenses link to them. */
	@Transactional(readOnly = true)
	public Category get(String uuid) {
		return categories.findByUuidAndUserId(uuid, currentUser.id())
				.orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
	}

	public Category create(CategoryRequest request) {
		long userId = currentUser.id();
		String name = request.name().strip();
		if (categories.existsByUserIdAndNameAndDeletedFalse(userId, name)) {
			throw new AppException(ErrorCode.CATEGORY_NAME_DUPLICATE);
		}
		Category category = new Category(userId, name, request.color(), false, clock.instant());
		category.change(name, request.color(), clean(request.icon()));
		return categories.save(category);
	}

	public Category update(String uuid, CategoryRequest request) {
		Category category = active(uuid);
		String name = request.name().strip();
		if (categories.existsByUserIdAndNameAndDeletedFalseAndIdNot(category.getUserId(), name, category.getId())) {
			throw new AppException(ErrorCode.CATEGORY_NAME_DUPLICATE);
		}
		category.change(name, request.color(), clean(request.icon()));
		return category;
	}

	/**
	 * Unset the old default, flush, then set the new one. Without the flush, Hibernate sends the
	 * two UPDATEs in the order it loaded the entities, not in the order of these lines; if the new
	 * default was loaded first, its UPDATE runs first, the ledger has two defaults for one
	 * statement, and V5's unique index refuses it (lesson 17).
	 */
	public Category makeDefault(String uuid) {
		Category next = active(uuid);
		if (next.isDefaultCategory()) {
			return next;
		}
		categories.findFirstByUserIdAndDefaultCategoryTrueAndDeletedFalse(next.getUserId())
				.ifPresent(Category::unsetDefault);
		categories.flush();
		next.makeDefault();
		return next;
	}

	public void delete(String uuid) {
		Category category = active(uuid);
		if (category.isDefaultCategory()) {
			throw new AppException(ErrorCode.DEFAULT_CATEGORY_NOT_DELETABLE);
		}
		category.markDeleted();
	}

	private Category active(String uuid) {
		return categories.findByUuidAndUserIdAndDeletedFalse(uuid, currentUser.id())
				.orElseThrow(() -> new AppException(ErrorCode.CATEGORY_NOT_FOUND));
	}

	private static String clean(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
