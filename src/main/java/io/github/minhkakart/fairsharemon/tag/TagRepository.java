package io.github.minhkakart.fairsharemon.tag;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** No global filter on deleted rows: every method says whether it wants them. */
public interface TagRepository extends JpaRepository<Tag, Long> {

	Optional<Tag> findByUuidAndUserId(String uuid, Long userId);

	Optional<Tag> findByUuidAndUserIdAndDeletedFalse(String uuid, Long userId);

	// The name column uses utf8mb4_unicode_ci, so "trip" finds "Trip".
	boolean existsByUserIdAndNameAndDeletedFalse(Long userId, String name);

	boolean existsByUserIdAndNameAndDeletedFalseAndIdNot(Long userId, String name, Long id);

	/** The most recently deleted tag with this name, to bring back instead of creating a new one. */
	Optional<Tag> findFirstByUserIdAndNameAndDeletedTrueOrderByIdDesc(Long userId, String name);

	List<Tag> findByUserIdOrderByNameAsc(Long userId);

	List<Tag> findByUserIdAndDeletedFalseOrderByNameAsc(Long userId);

}
