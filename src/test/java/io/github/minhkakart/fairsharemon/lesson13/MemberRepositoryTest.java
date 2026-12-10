package io.github.minhkakart.fairsharemon.lesson13;

import java.time.Instant;

import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.testsupport.SharedMariaDb;
import io.github.minhkakart.fairsharemon.user.User;
import io.github.minhkakart.fairsharemon.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The repository alone: @DataJpaTest starts JPA, Flyway and the repositories, nothing from the web
 * or service layers. Against the shared MariaDB container, not an in-memory database, so the
 * collation and the SQL are the real ones. Every test is rolled back.
 */
@DataJpaTest
@ActiveProfiles("test")
@ImportTestcontainers(SharedMariaDb.class)
class MemberRepositoryTest {

	private static final Instant NOW = Instant.parse("2026-12-10T05:00:00Z");

	@Autowired
	MemberRepository members;

	@Autowired
	UserRepository users;

	private long userId;

	@BeforeEach
	void aFreshLedger() {
		userId = users.save(new User("repo-" + System.nanoTime() % 1_000_000_000, "!", NOW)).getId();
	}

	private Member add(String name, boolean owner, boolean deleted) {
		Member member = new Member(userId, name, owner, NOW);
		ReflectionTestUtils.setField(member, "deleted", deleted);
		return members.save(member);
	}

	@Test
	void theOwnerComesFirstThenNamesIgnoringCase() {
		add("binh", false, false);
		add("An", false, false);
		add("Owner", true, false);
		add("Chi", false, false);

		assertThat(members.findByUserIdAndDeletedFalseOrderByOwnerRepresentativeDescNameAsc(userId))
				.extracting(Member::getName)
				.containsExactly("Owner", "An", "binh", "Chi");
	}

	@Test
	void deletedMembersAreLeftOutUnlessAskedFor() {
		add("Owner", true, false);
		add("Gone", false, true);

		assertThat(members.findByUserIdAndDeletedFalseOrderByOwnerRepresentativeDescNameAsc(userId))
				.extracting(Member::getName).containsExactly("Owner");
		assertThat(members.findByUserIdOrderByOwnerRepresentativeDescNameAsc(userId))
				.extracting(Member::getName).containsExactly("Owner", "Gone");
	}

	@Test
	void aLookupByUuidNeedsTheRightUser() {
		Member lan = add("Lan", false, false);

		assertThat(members.findByUuidAndUserId(lan.getUuid(), userId)).isPresent();
		assertThat(members.findByUuidAndUserId(lan.getUuid(), userId + 1_000_000)).isEmpty();
	}

	@Test
	void theDemoUserFromTheRepeatableMigrationIsThere() {
		assertThat(users.findByUsername("demo")).isPresent();
	}

}
