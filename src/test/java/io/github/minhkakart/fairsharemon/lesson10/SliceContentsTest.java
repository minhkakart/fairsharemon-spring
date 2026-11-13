package io.github.minhkakart.fairsharemon.lesson10;

import java.time.Clock;

import io.github.minhkakart.fairsharemon.api.ApiExceptionHandler;
import io.github.minhkakart.fairsharemon.api.ApiResponseWrapper;
import io.github.minhkakart.fairsharemon.config.ApiVersionConfig;
import io.github.minhkakart.fairsharemon.health.HealthController;
import io.github.minhkakart.fairsharemon.json.MoneyJsonModule;
import io.github.minhkakart.fairsharemon.member.InMemoryMemberRepository;
import io.github.minhkakart.fairsharemon.member.MemberController;
import io.github.minhkakart.fairsharemon.member.MemberService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;

/** What @WebMvcTest(MemberController.class) puts in the context, and what it leaves out. */
@WebMvcTest(MemberController.class)
class SliceContentsTest {

	@Autowired
	ApplicationContext context;

	@MockitoBean
	MemberService members;

	@Test
	void theWebLayerIsThere() {
		assertThat(context.getBeansOfType(MemberController.class)).hasSize(1);
		assertThat(context.getBeansOfType(ApiExceptionHandler.class)).hasSize(1); // @RestControllerAdvice
		assertThat(context.getBeansOfType(ApiResponseWrapper.class)).hasSize(1); // @RestControllerAdvice
		assertThat(context.getBeansOfType(ApiVersionConfig.class)).hasSize(1); // a WebMvcConfigurer
		assertThat(context.getBeansOfType(MoneyJsonModule.class)).hasSize(1); // a Jackson module
	}

	@Test
	void theRestIsNot() {
		assertThat(context.getBeansOfType(HealthController.class)).isEmpty(); // not the controller under test
		assertThat(context.getBeansOfType(InMemoryMemberRepository.class)).isEmpty();
		assertThat(context.getBeansOfType(Clock.class)).isEmpty();
	}

	@Test
	void theServiceIsAMock() {
		assertThat(Mockito.mockingDetails(context.getBean(MemberService.class)).isMock()).isTrue();
	}

}
