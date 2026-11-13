package io.github.minhkakart.fairsharemon.member;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/** The service with a real in-memory repository and a fixed clock. No Spring at all. */
class MemberServiceTest {

	private static final Instant NOW = Instant.parse("2026-11-20T05:00:00Z");

	private final InMemoryMemberRepository repository = new InMemoryMemberRepository();

	private final MemberService service = new MemberService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

	@Test
	void createStripsTheNameAndStampsTheClock() {
		Member created = service.create("  Lan  ");

		assertThat(created.name()).isEqualTo("Lan");
		assertThat(created.createdAt()).isEqualTo(NOW);
		assertThat(created.ownerRepresentative()).isFalse();
		assertThat(service.get(created.uuid())).isEqualTo(created);
	}

	@Test
	void anUnknownUuidIsMemberNotFound() {
		assertThatExceptionOfType(AppException.class)
				.isThrownBy(() -> service.get("nobody"))
				.satisfies(ex -> assertThat(ex.code()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND));
	}

	@Test
	void aDeletedMemberIsNotFoundEither() {
		repository.save(new Member("gone", "Binh", false, true, NOW));

		assertThatExceptionOfType(AppException.class).isThrownBy(() -> service.get("gone"));
	}

	@Test
	void renamingKeepsEverythingElse() {
		Member created = service.create("Minh");

		Member renamed = service.rename(created.uuid(), " Minh N. ");

		assertThat(renamed).isEqualTo(created.withName("Minh N."));
	}

	@Test
	void renamingAnUnknownMemberIsMemberNotFound() {
		assertThatExceptionOfType(AppException.class).isThrownBy(() -> service.rename("nobody", "x"));
	}

}
