package io.github.minhkakart.fairsharemon.member;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The service's own rules, with a mocked repository and a fixed clock. No Spring, no database.
 * What the database does with the entity (dirty checking) is tested in lesson11.
 */
class MemberServiceTest {

	private static final Instant NOW = Instant.parse("2026-11-20T05:00:00Z");

	private static final long USER_ID = 7L;

	private final MemberRepository repository = mock(MemberRepository.class);

	private final MemberService service = new MemberService(repository, () -> USER_ID, Clock.fixed(NOW, ZoneOffset.UTC));

	private static Member member(String uuid, String name, boolean deleted) {
		Member member = new Member(USER_ID, name, false, NOW);
		ReflectionTestUtils.setField(member, "uuid", uuid);
		ReflectionTestUtils.setField(member, "deleted", deleted);
		return member;
	}

	@Test
	void createStripsTheNameStampsTheClockAndUsesTheCurrentUser() {
		when(repository.save(any(Member.class))).thenAnswer(call -> call.getArgument(0));

		Member created = service.create("  Lan  ");

		assertThat(created.getName()).isEqualTo("Lan");
		assertThat(created.getCreatedAt()).isEqualTo(NOW);
		assertThat(created.getUserId()).isEqualTo(USER_ID);
		assertThat(created.isOwnerRepresentative()).isFalse();
	}

	@Test
	void everyLookupIsScopedToTheCurrentUser() {
		when(repository.findByUuidAndUserId("m-1", USER_ID)).thenReturn(Optional.of(member("m-1", "Lan", false)));

		assertThat(service.get("m-1").getName()).isEqualTo("Lan");
		verify(repository).findByUuidAndUserId("m-1", USER_ID);
	}

	@Test
	void anUnknownUuidIsMemberNotFound() {
		when(repository.findByUuidAndUserId("nobody", USER_ID)).thenReturn(Optional.empty());

		assertThatExceptionOfType(AppException.class)
				.isThrownBy(() -> service.get("nobody"))
				.satisfies(ex -> assertThat(ex.code()).isEqualTo(ErrorCode.MEMBER_NOT_FOUND));
	}

	@Test
	void aDeletedMemberIsNotFoundEither() {
		when(repository.findByUuidAndUserId("gone", USER_ID)).thenReturn(Optional.of(member("gone", "Binh", true)));

		assertThatExceptionOfType(AppException.class).isThrownBy(() -> service.get("gone"));
	}

	@Test
	void renamingChangesTheEntityAndNeverCallsSave() {
		Member lan = member("m-1", "Lan", false);
		when(repository.findByUuidAndUserId("m-1", USER_ID)).thenReturn(Optional.of(lan));

		Member renamed = service.rename("m-1", " Lan N. ");

		assertThat(renamed).isSameAs(lan);
		assertThat(renamed.getName()).isEqualTo("Lan N.");
		verify(repository, never()).save(any());
	}

	@Test
	void renamingAnUnknownMemberIsMemberNotFound() {
		when(repository.findByUuidAndUserId("nobody", USER_ID)).thenReturn(Optional.empty());

		assertThatExceptionOfType(AppException.class).isThrownBy(() -> service.rename("nobody", "x"));
	}

}
