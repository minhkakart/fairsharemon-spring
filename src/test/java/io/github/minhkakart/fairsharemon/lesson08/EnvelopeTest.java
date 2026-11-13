package io.github.minhkakart.fairsharemon.lesson08;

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

/** Every answer of the real application, success or failure, in the same envelope. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EnvelopeTest {

	@Autowired
	MockMvcTester mvc;

	private MvcTestResult postMember(String json) {
		return mvc.post().uri("/api/v1/members").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	@Test
	void aSuccessIsWrapped() {
		MvcTestResult result = postMember("{\"name\":\"Lan\"}");

		assertThat(result).hasStatus(HttpStatus.CREATED);
		assertThat(result).bodyJson().extractingPath("$.isSuccess").isEqualTo(true);
		assertThat(result).bodyJson().extractingPath("$.error").isNull();
		assertThat(result).bodyJson().extractingPath("$.data.name").isEqualTo("Lan");
	}

	@Test
	void aListIsWrappedToo() {
		postMember("{\"name\":\"Huy\"}");

		assertThat(mvc.get().uri("/api/v1/members"))
				.hasStatusOk()
				.bodyJson().extractingPath("$.data[*].name").asArray().contains("Huy");
	}

	@Test
	void theHealthEndpointIsWrapped() {
		assertThat(mvc.get().uri("/api/v1/health"))
				.hasStatusOk()
				.bodyJson().isLenientlyEqualTo("{\"data\":{\"status\":\"UP\"},\"isSuccess\":true,\"error\":null}");
	}

	@Test
	void anUnknownMemberIs404WithItsOwnCode() {
		assertThat(mvc.get().uri("/api/v1/members/{uuid}", "nobody"))
				.hasStatus(HttpStatus.NOT_FOUND)
				.bodyJson().isStrictlyEqualTo(
						"{\"data\":null,\"isSuccess\":false,\"error\":{\"code\":3000,\"message\":\"Member not found.\"}}");
	}

	@Test
	void aValidationErrorListsTheFields() {
		MvcTestResult result = postMember("{\"name\":\"  \"}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().isStrictlyEqualTo("""
				{"data":null,"isSuccess":false,"error":{"code":1001,"message":"The submitted data is invalid.",
				 "fields":{"name":["must not be blank"]}}}""");
	}

	@Test
	void aBodyThatIsNotJsonIs400() {
		MvcTestResult result = postMember("{\"name\":");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result).bodyJson().extractingPath("$.error.code").isEqualTo(1001);
	}

	@Test
	void anUnknownUrlIs404() {
		MvcTestResult result = mvc.get().uri("/api/v1/nothing-here").exchange();

		assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
		assertThat(result).bodyJson().extractingPath("$.error.code").isEqualTo(1003);
	}

	@Test
	void aWrongMethodIs405() {
		MvcTestResult result = mvc.delete().uri("/api/v1/members").exchange();

		assertThat(result).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
		assertThat(result).bodyJson().extractingPath("$.isSuccess").isEqualTo(false);
	}

}
