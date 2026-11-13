package io.github.minhkakart.fairsharemon.lesson06;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/** The members API over HTTP, inside the full application context. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberApiTest {

	@Autowired
	MockMvcTester mvc;

	private String create(String name) {
		MvcTestResult result = mvc.post().uri("/api/v1/members")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"" + name + "\"}")
				.exchange();
		assertThat(result).hasStatus(HttpStatus.CREATED);
		return result.getResponse().getHeader("Location").substring("/api/v1/members/".length());
	}

	@Test
	void creatingAMemberAnswers201WithALocationAndTheContractFieldNames() {
		MvcTestResult result = mvc.post().uri("/api/v1/members")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"  Lan  \"}")
				.exchange();

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).headers().hasHeaderSatisfying("Location",
				values -> assertThat(values.getFirst()).startsWith("/api/v1/members/"));
		assertThat(result).bodyJson().extractingPath("$.name").isEqualTo("Lan");
		assertThat(result).bodyJson().extractingPath("$.isOwnerRepresentative").isEqualTo(false);
		assertThat(result).bodyJson().extractingPath("$.isDeleted").isEqualTo(false);
		assertThat(result).bodyJson().extractingPath("$.createdAt").asString().endsWith("Z");
	}

	@Test
	void aKnownMemberIs200() {
		String uuid = create("Huy");

		assertThat(mvc.get().uri("/api/v1/members/{uuid}", uuid))
				.hasStatusOk()
				.bodyJson().extractingPath("$.uuid").isEqualTo(uuid);
	}

	@Test
	void anUnknownMemberIs404WithNoBody() {
		MvcTestResult result = mvc.get().uri("/api/v1/members/{uuid}", "no-such-member").exchange();

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(result).body().isEmpty();
	}

	@Test
	void renamingChangesTheNameAndKeepsTheRest() {
		String uuid = create("Minh");

		assertThat(mvc.put().uri("/api/v1/members/{uuid}", uuid)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Minh N.\"}"))
				.hasStatusOk()
				.bodyJson().extractingPath("$.name").isEqualTo("Minh N.");

		assertThat(mvc.get().uri("/api/v1/members/{uuid}", uuid))
				.bodyJson().extractingPath("$.name").isEqualTo("Minh N.");
	}

	@Test
	void renamingAnUnknownMemberIs404() {
		assertThat(mvc.put().uri("/api/v1/members/{uuid}", "no-such-member")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"x\"}"))
				.hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void listingWorksWithoutTheIncludeDeletedParameter() {
		create("Anh");

		assertThat(mvc.get().uri("/api/v1/members"))
				.hasStatusOk()
				.bodyJson().extractingPath("$[*].name").asArray().contains("Anh");
	}

	@Test
	void theFirstTryControllerFromTheTrapsTestIsNotPartOfTheApp() {
		assertThat(mvc.get().uri("/members?includeDeleted=true")).hasStatus(HttpStatus.NOT_FOUND);
	}

}
