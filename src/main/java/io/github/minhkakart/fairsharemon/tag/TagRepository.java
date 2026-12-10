package io.github.minhkakart.fairsharemon.tag;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TagRepository extends JpaRepository<Tag, Long> {

	Optional<Tag> findByUuidAndUserIdAndDeletedFalse(String uuid, Long userId);

}
