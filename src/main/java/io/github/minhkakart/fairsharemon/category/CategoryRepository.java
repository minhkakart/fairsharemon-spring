package io.github.minhkakart.fairsharemon.category;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {

	Optional<Category> findByUuidAndUserIdAndDeletedFalse(String uuid, Long userId);

	/** The category an expense gets when the request names none. Exactly one per ledger (lesson 17). */
	Optional<Category> findFirstByUserIdAndDefaultCategoryTrueAndDeletedFalse(Long userId);

}
