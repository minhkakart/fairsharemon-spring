package io.github.minhkakart.fairsharemon.member;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import org.springframework.stereotype.Service;

/**
 * List, read, add and rename members. A uuid that matches nothing is MEMBER_NOT_FOUND (404), the
 * same answer a member of another ledger will get once there are users.
 */
@Service
public class MemberService {

	private final InMemoryMemberRepository repository;

	private final Clock clock;

	public MemberService(InMemoryMemberRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	public List<Member> list(boolean includeDeleted) {
		return repository.findAll(includeDeleted);
	}

	public Member get(String uuid) {
		return repository.findByUuid(uuid)
				.filter(member -> !member.deleted())
				.orElseThrow(() -> new AppException(ErrorCode.MEMBER_NOT_FOUND));
	}

	public Member create(String name) {
		Member member = new Member(UUID.randomUUID().toString(), clean(name), false, false, clock.instant());
		return repository.save(member);
	}

	public Member rename(String uuid, String newName) {
		return repository.save(get(uuid).withName(clean(newName)));
	}

	// The request is already validated (not blank, at most 100 characters); just drop surrounding spaces.
	private static String clean(String name) {
		return Objects.requireNonNullElse(name, "").strip();
	}

}
