package io.github.minhkakart.fairsharemon.member;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * List, read, add and rename the current user's members. A uuid that matches nothing, or matches a
 * member of another ledger, is MEMBER_NOT_FOUND (404).
 */
@Service
public class MemberService {

	private final MemberRepository repository;

	private final CurrentUser currentUser;

	private final Clock clock;

	public MemberService(MemberRepository repository, CurrentUser currentUser, Clock clock) {
		this.repository = repository;
		this.currentUser = currentUser;
		this.clock = clock;
	}

	public List<Member> list(boolean includeDeleted) {
		long userId = currentUser.id();
		return includeDeleted
				? repository.findByUserIdOrderByOwnerRepresentativeDescNameAsc(userId)
				: repository.findByUserIdAndDeletedFalseOrderByOwnerRepresentativeDescNameAsc(userId);
	}

	public Member get(String uuid) {
		return repository.findByUuidAndUserId(uuid, currentUser.id())
				.filter(member -> !member.isDeleted())
				.orElseThrow(() -> new AppException(ErrorCode.MEMBER_NOT_FOUND));
	}

	@Transactional
	public Member create(String name) {
		return repository.save(new Member(currentUser.id(), clean(name), false, clock.instant()));
	}

	/**
	 * No save() here. get() loads the member into this transaction's persistence context, and at
	 * commit Hibernate writes whatever changed. Without @Transactional the entity would be detached
	 * as soon as get() returned, and the new name would never reach the database.
	 */
	@Transactional
	public Member rename(String uuid, String newName) {
		Member member = get(uuid);
		member.rename(clean(newName));
		return member;
	}

	/**
	 * Soft delete: the member disappears from the list and can no longer be picked as a payer or
	 * given a share, but every expense that already names them keeps showing them (lesson 17).
	 */
	@Transactional
	public void delete(String uuid) {
		Member member = get(uuid);
		if (member.isOwnerRepresentative()) {
			throw new AppException(ErrorCode.OWNER_REPRESENTATIVE_NOT_DELETABLE);
		}
		member.markDeleted();
	}

	// The request is already validated (not blank, at most 100 characters); just drop surrounding spaces.
	private static String clean(String name) {
		return Objects.requireNonNullElse(name, "").strip();
	}

}
