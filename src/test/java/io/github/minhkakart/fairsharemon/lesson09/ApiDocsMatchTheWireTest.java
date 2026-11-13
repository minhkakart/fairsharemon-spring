package io.github.minhkakart.fairsharemon.lesson09;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/** What /v3/api-docs promises, checked against what the API actually sends. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiDocsMatchTheWireTest {

	private static final String LIST = "$.paths['/api/v{version}/members'].get";

	private static final String CREATE = "$.paths['/api/v{version}/members'].post";

	private static final String GET_ONE = "$.paths['/api/v{version}/members/{uuid}'].get";

	@Autowired
	MockMvcTester mvc;

	private MvcTestResult docs() {
		return mvc.get().uri("/v3/api-docs").exchange();
	}

	@Test
	void theDocumentedSuccessBodyIsTheEnvelope() {
		String ok = LIST + ".responses['200'].content['application/json'].schema";

		assertThat(docs()).bodyJson().extractingPath(ok + ".properties").asMap()
				.containsOnlyKeys("data", "isSuccess", "error");
		assertThat(docs()).bodyJson().extractingPath(ok + ".properties.data.items.$ref")
				.isEqualTo("#/components/schemas/MemberResponse");

		// ...and that is what the wire carries
		assertThat(mvc.get().uri("/api/v1/members")).bodyJson().extractingPath("$").asMap()
				.containsOnlyKeys("data", "isSuccess", "error");
	}

	@Test
	void creatingIsDocumentedAs201() {
		assertThat(docs()).bodyJson().extractingPath(CREATE + ".responses").asMap()
				.containsKey("201")
				.doesNotContainKey("200");
	}

	@Test
	void errorsAreDocumented() {
		assertThat(docs()).bodyJson().extractingPath(GET_ONE + ".responses").asMap().containsKeys("400", "404");
		assertThat(docs()).bodyJson().extractingPath("$.components.schemas.ApiError.properties").asMap()
				.containsOnlyKeys("code", "message", "fields");
	}

	@Test
	void theVersionInThePathIsADeclaredParameter() {
		assertThat(docs()).bodyJson().extractingPath(LIST + ".parameters[?(@.name == 'version')].in").asArray()
				.containsExactly("path");
	}

}
