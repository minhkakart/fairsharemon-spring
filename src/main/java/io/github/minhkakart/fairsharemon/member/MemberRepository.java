package io.github.minhkakart.fairsharemon.member;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data writes the implementation. Each query comes from the method name: findBy, the
 * properties joined by And, then OrderBy. Every lookup includes the user id, so a member of
 * another ledger is simply not found.
 */
public interface MemberRepository extends JpaRepository<Member, Long> {

	Optional<Member> findByUuidAndUserId(String uuid, Long userId);

	// The columns use utf8mb4_unicode_ci, so the database sorts names without regard to case.
	List<Member> findByUserIdOrderByOwnerRepresentativeDescNameAsc(Long userId);

	List<Member> findByUserIdAndDeletedFalseOrderByOwnerRepresentativeDescNameAsc(Long userId);

	// What an expense or a share may point at: a member of this ledger that is not deleted.
	Optional<Member> findByUuidAndUserIdAndDeletedFalse(String uuid, Long userId);

	Optional<Member> findByUserIdAndOwnerRepresentativeTrue(Long userId);

}
