package io.github.minhkakart.fairsharemon.lesson07;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MemberValidationTest {

	@Autowired
	MockMvcTester mvc;

	private MvcTestResult post(String json) {
		return mvc.post().uri("/api/v1/members").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
	}

	private static String fieldErrors(MvcTestResult result) {
		return ((MethodArgumentNotValidException) result.getMvcResult().getResolvedException()).getBindingResult()
				.getFieldErrors().stream()
				.map(error -> error.getField() + ": " + error.getDefaultMessage())
				.sorted()
				.toList()
				.toString();
	}

	@Test
	void aBlankNameIsRejectedBeforeTheServiceRuns() {
		MvcTestResult result = post("{\"name\":\"   \"}");

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result.getMvcResult().getResolvedException()).isInstanceOf(MethodArgumentNotValidException.class);
		assertThat(fieldErrors(result)).isEqualTo("[name: must not be blank]");
	}

	@Test
	void aMissingNameIsRejected() {
		assertThat(fieldErrors(post("{}"))).isEqualTo("[name: must not be blank]");
	}

	@Test
	void aHundredCharactersIsTheLimit() {
		assertThat(post("{\"name\":\"" + "a".repeat(100) + "\"}")).hasStatus(HttpStatus.CREATED);

		MvcTestResult tooLong = post("{\"name\":\"" + "a".repeat(101) + "\"}");
		assertThat(tooLong).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(fieldErrors(tooLong)).isEqualTo("[name: size must be between 0 and 100]");
	}

	@Test
	void renamingIsValidatedToo() {
		assertThat(mvc.put().uri("/api/v1/members/{uuid}", "any")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\"}"))
				.hasStatus(HttpStatus.BAD_REQUEST);
	}

}
