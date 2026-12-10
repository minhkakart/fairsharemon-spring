package io.github.minhkakart.fairsharemon.lesson11;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberRepository;
import io.github.minhkakart.fairsharemon.member.MemberService;
import io.github.minhkakart.fairsharemon.user.CurrentUser;
import io.github.minhkakart.fairsharemon.user.User;
import io.github.minhkakart.fairsharemon.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

/** The uuid Hibernate generates, the derived queries, and members of another ledger. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EntityBasicsTest {

	@Autowired
	MemberService service;

	@Autowired
	MemberRepository members;

	@Autowired
	UserRepository users;

	@Autowired
	CurrentUser currentUser;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	MockMvcTester mvc;

	private final List<Long> createdUsers = new ArrayList<>();

	private final List<String> createdMembers = new ArrayList<>();

	@AfterEach
	void deleteWhatThisTestCreated() {
		createdMembers.forEach(uuid -> jdbc.update("DELETE FROM members WHERE uuid = ?", uuid));
		// ON DELETE CASCADE removes the other user's members with it.
		createdUsers.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
	}

	@Test
	void theUuidIsAVersion7UuidSetBySave() {
		Instant before = Instant.now();

		Member member = service.create("Lan");
		createdMembers.add(member.getUuid());

		UUID uuid = UUID.fromString(member.getUuid());
		assertThat(uuid.version()).isEqualTo(7);
		// The first 48 bits of a UUIDv7 are the creation time in milliseconds, so ids sort by age.
		Instant embedded = Instant.ofEpochMilli(uuid.getMostSignificantBits() >>> 16);
		assertThat(embedded).isBetween(before.minusSeconds(1), Instant.now().plusSeconds(1));
	}

	@Test
	void theDemoUserAndItsOwnerRepresentativeAreSeeded() {
		assertThat(users.findByUsername("demo")).get().extracting(User::getId).isEqualTo(currentUser.id());
		assertThat(service.list(false)).filteredOn(Member::isOwnerRepresentative).hasSize(1);
	}

	@Test
	void theOwnerRepresentativeIsListedFirst() {
		createdMembers.add(service.create("Anh").getUuid());

		assertThat(service.list(false).getFirst().isOwnerRepresentative()).isTrue();
	}

	@Test
	void aMemberOfAnotherLedgerIsNotFound() {
		User other = users.save(new User("other-" + System.nanoTime() % 1_000_000_000, "!", Instant.now()));
		createdUsers.add(other.getId());
		Member theirs = members.save(new Member(other.getId(), "Not yours", false, Instant.now()));

		assertThat(members.findByUuidAndUserId(theirs.getUuid(), currentUser.id())).isEmpty();
		assertThat(members.findByUuidAndUserId(theirs.getUuid(), other.getId())).isPresent();
		assertThat(mvc.get().uri("/api/v1/members/{uuid}", theirs.getUuid()))
				.hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson().extractingPath("$.error.code").isEqualTo(3000);
		assertThat(service.list(true)).extracting(Member::getUuid).doesNotContain(theirs.getUuid());
	}

	@Test
	void createdAtSurvivesTheRoundTripAsUtc() {
		Member member = service.create("Huy");
		createdMembers.add(member.getUuid());

		Instant stored = members.findByUuidAndUserId(member.getUuid(), currentUser.id()).orElseThrow().getCreatedAt();
		assertThat(Duration.between(member.getCreatedAt(), stored).abs()).isLessThan(Duration.ofMillis(1));
		String raw = jdbc.queryForObject("SELECT DATE_FORMAT(created_at, '%Y-%m-%dT%H:%i:%s') FROM members WHERE uuid = ?",
				String.class, member.getUuid());
		assertThat(raw).isEqualTo(member.getCreatedAt().toString().substring(0, 19));
	}

}
