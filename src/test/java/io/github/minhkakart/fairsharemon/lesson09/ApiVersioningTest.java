package io.github.minhkakart.fairsharemon.lesson09;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.accept.InvalidApiVersionException;

import static org.assertj.core.api.Assertions.assertThat;

/** spring.mvc.apiversion.use.path-segment=1 with only version 1 supported. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiVersioningTest {

	@Autowired
	MockMvcTester mvc;

	@Test
	void versionOneIsServed() {
		assertThat(mvc.get().uri("/api/v1/members")).hasStatusOk();
		assertThat(mvc.get().uri("/api/v1.0/members")).hasStatusOk();
	}

	@Test
	void anUnsupportedVersionIs400NotA404() {
		MvcTestResult result = mvc.get().uri("/api/v2/members").exchange();

		assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
		assertThat(result.getMvcResult().getResolvedException()).isInstanceOf(InvalidApiVersionException.class);
		assertThat(result).bodyJson().extractingPath("$.error.code").isEqualTo(1001);
	}

	@Test
	void swaggerIsNotVersioned() {
		assertThat(mvc.get().uri("/v3/api-docs")).hasStatusOk();
		assertThat(mvc.get().uri("/swagger-ui/index.html")).hasStatusOk();
	}

}
