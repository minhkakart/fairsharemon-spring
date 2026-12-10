package io.github.minhkakart.fairsharemon.category;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * No global filter on deleted rows: every method says whether it wants them. An expense can point
 * at a deleted category, and its history must still show it.
 */
public interface CategoryRepository extends JpaRepository<Category, Long> {

	Optional<Category> findByUuidAndUserId(String uuid, Long userId);

	Optional<Category> findByUuidAndUserIdAndDeletedFalse(String uuid, Long userId);

	/** The category an expense gets when the request names none. Exactly one per ledger (V5). */
	Optional<Category> findFirstByUserIdAndDefaultCategoryTrueAndDeletedFalse(Long userId);

	// The name column uses utf8mb4_unicode_ci, so "food" finds "Food".
	boolean existsByUserIdAndNameAndDeletedFalse(Long userId, String name);

	boolean existsByUserIdAndNameAndDeletedFalseAndIdNot(Long userId, String name, Long id);

	List<Category> findByUserIdOrderByDefaultCategoryDescNameAsc(Long userId);

	List<Category> findByUserIdAndDeletedFalseOrderByDefaultCategoryDescNameAsc(Long userId);

}
