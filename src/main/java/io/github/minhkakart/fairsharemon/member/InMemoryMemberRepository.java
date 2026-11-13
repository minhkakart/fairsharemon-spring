package io.github.minhkakart.fairsharemon.member;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Repository;

/**
 * Keeps members in memory until the database arrives. This bean is a singleton shared by every
 * request thread, so the map has to be a concurrent one.
 */
@Repository
public class InMemoryMemberRepository {

	private static final Comparator<Member> OWNER_FIRST_THEN_NAME = Comparator
			.comparing(Member::ownerRepresentative).reversed()
			.thenComparing(Member::name, String.CASE_INSENSITIVE_ORDER);

	private final Map<String, Member> members = new ConcurrentHashMap<>();

	public List<Member> findAll(boolean includeDeleted) {
		return members.values().stream()
				.filter(member -> includeDeleted || !member.deleted())
				.sorted(OWNER_FIRST_THEN_NAME)
				.toList();
	}

	public Optional<Member> findByUuid(String uuid) {
		return Optional.ofNullable(members.get(uuid));
	}

	public Member save(Member member) {
		members.put(member.uuid(), member);
		return member;
	}

}
