package io.github.minhkakart.fairsharemon.member;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryMemberRepositoryTest {

	private static final Instant T = Instant.parse("2026-11-13T08:00:00Z");

	@Test
	void listsTheOwnerRepresentativeFirstThenByNameAndHidesDeletedMembers() {
		InMemoryMemberRepository repository = new InMemoryMemberRepository();
		repository.save(new Member("1", "lan", false, false, T));
		repository.save(new Member("2", "Toi", true, false, T));
		repository.save(new Member("3", "Anh", false, false, T));
		repository.save(new Member("4", "Binh", false, true, T));

		assertThat(repository.findAll(false)).extracting(Member::name).containsExactly("Toi", "Anh", "lan");
		assertThat(repository.findAll(true)).extracting(Member::name).containsExactly("Toi", "Anh", "Binh", "lan");
	}

}
