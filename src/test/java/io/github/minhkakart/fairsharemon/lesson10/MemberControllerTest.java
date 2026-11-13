package io.github.minhkakart.fairsharemon.lesson10;

import java.time.Instant;
import java.util.List;

import io.github.minhkakart.fairsharemon.api.AppException;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import io.github.minhkakart.fairsharemon.member.Member;
import io.github.minhkakart.fairsharemon.member.MemberController;
import io.github.minhkakart.fairsharemon.member.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The web layer only: MemberController, the advice that writes the envelope, the version config
 * and Jackson. No repository, no Clock, no Tomcat. The service is a Mockito mock.
 */
@WebMvcTest(MemberController.class)
class MemberControllerTest {

	private static final Member LAN = new Member("m-1", "Lan", false, false, Instant.parse("2026-11-20T05:00:00Z"));

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	MemberService members;

	private MvcTestResult post(String json) {
		return mvc.post().uri("/api/v1/members").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	@Test
	void listingWrapsTheMembersAndDefaultsIncludeDeletedToFalse() {
		when(members.list(false)).thenReturn(List.of(LAN));

		assertThat(mvc.get().uri("/api/v1/members"))
				.hasStatusOk()
				.bodyJson().isStrictlyEqualTo("""
						{"data":[{"uuid":"m-1","name":"Lan","isOwnerRepresentative":false,"isDeleted":false,
						 "createdAt":"2026-11-20T05:00:00Z"}],"isSuccess":true,"error":null}""");
		verify(members).list(false);
	}

	@Test
	void includeDeletedIsPassedThrough() {
		mvc.get().uri("/api/v1/members?includeDeleted=true").exchange();

		verify(members).list(true);
	}

	@Test
	void anUnknownMemberIs404WithCode3000() {
		when(members.get("nobody")).thenThrow(new AppException(ErrorCode.MEMBER_NOT_FOUND));

		assertThat(mvc.get().uri("/api/v1/members/nobody"))
				.hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson().extractingPath("$.error.code").isEqualTo(3000);
	}

	@Test
	void creatingAnswers201WithALocation() {
		when(members.create("Lan")).thenReturn(LAN);

		MvcTestResult result = post("{\"name\":\"Lan\"}");

		assertThat(result).hasStatus(HttpStatus.CREATED).hasHeader("Location", "/api/v1/members/m-1");
		assertThat(result).bodyJson().extractingPath("$.data.uuid").isEqualTo("m-1");
	}

	@Test
	void aBlankNameNeverReachesTheService() {
		MvcTestResult result = post("{\"name\":\" \"}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.error.fields.name").asArray().containsExactly("must not be blank");
		verifyNoInteractions(members);
	}

	@Test
	void anUnsupportedVersionNeverReachesTheService() {
		assertThat(mvc.get().uri("/api/v2/members")).hasStatus(HttpStatus.BAD_REQUEST);
		verifyNoInteractions(members);
	}

}
