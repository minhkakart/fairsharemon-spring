package io.github.minhkakart.fairsharemon.lesson09;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.accept.InvalidApiVersionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/** A controller outside /api, with and without the first-try property. */
class PathSegmentTrapTest {

	@RestController
	static class OutsideApiController {

		@GetMapping("/webhooks/notes")
		String notes() {
			return "ok";
		}

	}

	@Nested
	@SpringBootTest(properties = "spring.mvc.apiversion.use.path-segment=1")
	@AutoConfigureMockMvc
	@ActiveProfiles("test")
	@Import(OutsideApiController.class)
	class WithThePropertyOnly {

		@Autowired
		MockMvcTester mvc;

		@Test
		void segmentOneOfEveryPathIsReadAsTheVersion() {
			MvcTestResult result = mvc.get().uri("/webhooks/notes").exchange();

			assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
			assertThat(result.getMvcResult().getResolvedException())
					.isInstanceOf(InvalidApiVersionException.class)
					.hasMessageContaining("Invalid API version: 'notes'");
		}

	}

	@Nested
	@SpringBootTest
	@AutoConfigureMockMvc
	@ActiveProfiles("test")
	@Import(OutsideApiController.class)
	class WithThePredicate {

		@Autowired
		MockMvcTester mvc;

		@Test
		void aPathOutsideApiHasNoVersion() {
			assertThat(mvc.get().uri("/webhooks/notes")).hasStatusOk();
		}

		@Test
		void apiPathsAreStillVersioned() {
			assertThat(mvc.get().uri("/api/v1/members")).hasStatusOk();
			assertThat(mvc.get().uri("/api/v2/members")).hasStatus(HttpStatus.BAD_REQUEST);
		}

	}

}
