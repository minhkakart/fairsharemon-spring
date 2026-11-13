package io.github.minhkakart.fairsharemon.lesson06;

import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The first version of the controller, before ResponseEntity. Status codes Spring picks for you
 * when you don't pick them yourself.
 */
class StatusCodeTrapsTest {

	record MemberView(String uuid, String name) {
	}

	// Nested in a test class, so Boot's test exclude filter keeps it out of @SpringBootTest contexts.
	@RestController
	static class FirstTryController {

		private final Map<String, MemberView> members = Map.of("m1", new MemberView("m1", "Lan"));

		@GetMapping("/members/{uuid}")
		MemberView get(@PathVariable String uuid) {
			return members.get(uuid); // null when the member doesn't exist
		}

		@GetMapping("/optional/{uuid}")
		Optional<MemberView> getOptional(@PathVariable String uuid) {
			return Optional.ofNullable(members.get(uuid));
		}

		@GetMapping("/members")
		String list(@RequestParam boolean includeDeleted) {
			return "includeDeleted=" + includeDeleted;
		}

	}

	private final MockMvcTester mvc = MockMvcTester.of(new FirstTryController());

	@Test
	void returningNullForAMissingMemberIs200WithAnEmptyBody() {
		MvcTestResult result = mvc.get().uri("/members/{uuid}", "someone-elses").exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).body().isEmpty();
	}

	@Test
	void returningAnEmptyOptionalIs200WithTheTextNull() {
		MvcTestResult result = mvc.get().uri("/optional/{uuid}", "someone-elses").exchange();

		assertThat(result).hasStatus(HttpStatus.OK);
		assertThat(result).body().asString().isEqualTo("null");
	}

	@Test
	void aPlainBooleanRequestParamIsRequired() {
		assertThat(mvc.get().uri("/members")).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(mvc.get().uri("/members?includeDeleted=true")).hasStatusOk();
	}

}
