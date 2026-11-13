package io.github.minhkakart.fairsharemon.lesson10;

import io.github.minhkakart.fairsharemon.member.MemberController;
import io.github.minhkakart.fairsharemon.member.MemberService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * My first try at the 404 test: no stubbing, because "the member doesn't exist". A Mockito mock
 * doesn't know that. It returns null, the controller maps null, and the answer is a 500.
 */
@WebMvcTest(MemberController.class)
class UnstubbedMockTest {

	@Autowired
	MockMvcTester mvc;

	@MockitoBean
	MemberService members;

	@Test
	void anUnstubbedMockReturnsNullItDoesNotThrow() {
		MvcTestResult result = mvc.get().uri("/api/v1/members/nobody").exchange();

		assertThat(result).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(result).bodyJson().extractingPath("$.error.code").isEqualTo(1000);
		assertThat(result.getMvcResult().getResolvedException()).isInstanceOf(NullPointerException.class);
	}

}
