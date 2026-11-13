package io.github.minhkakart.fairsharemon.member;

import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

/**
 * List, read, add and rename members. A uuid that matches nothing gives an empty Optional, and
 * the web layer decides what that means over HTTP.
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

	public Optional<Member> get(String uuid) {
		return repository.findByUuid(uuid).filter(member -> !member.deleted());
	}

	public Member create(String name) {
		Member member = new Member(UUID.randomUUID().toString(), clean(name), false, false, clock.instant());
		return repository.save(member);
	}

	public Optional<Member> rename(String uuid, String newName) {
		return get(uuid).map(member -> repository.save(member.withName(clean(newName))));
	}

	// The request is already validated (not blank, at most 100 characters); just drop surrounding spaces.
	private static String clean(String name) {
		return Objects.requireNonNullElse(name, "").strip();
	}

}
