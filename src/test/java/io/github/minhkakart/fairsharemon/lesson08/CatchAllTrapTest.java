package io.github.minhkakart.fairsharemon.lesson08;

import io.github.minhkakart.fairsharemon.api.ApiExceptionHandler;
import io.github.minhkakart.fairsharemon.api.ApiResult;
import io.github.minhkakart.fairsharemon.api.ErrorCode;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * My first exception advice had a single catch-all handler. These tests run the same requests
 * against it and against ApiExceptionHandler, with MockMvc in standalone mode.
 */
class CatchAllTrapTest {

	record Note(String text) {
	}

	@RestController
	static class NotesController {

		@GetMapping("/notes")
		Note get() {
			return new Note("hello");
		}

		@PostMapping("/notes")
		Note add(@RequestBody Note note) {
			return note;
		}

		@GetMapping("/greeting")
		String greeting() {
			return "hello";
		}

	}

	@RestControllerAdvice
	static class FirstTryAdvice {

		@ExceptionHandler(Exception.class)
		ResponseEntity<Object> anything(Exception ex) {
			return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiResult.failure(ErrorCode.INTERNAL_ERROR));
		}

	}

	// Wraps every body, whatever converter writes it.
	@RestControllerAdvice
	static class WrapEverything implements ResponseBodyAdvice<Object> {

		@Override
		public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
			return true;
		}

		@Override
		public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
				Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request,
				ServerHttpResponse response) {
			return ApiResult.success(body);
		}

	}

	private static MockMvcTester mvc(Object... advice) {
		return MockMvcTester.create(MockMvcBuilders.standaloneSetup(new NotesController())
				.setControllerAdvice(advice)
				.build());
	}

	private final MockMvcTester firstTry = mvc(new FirstTryAdvice());

	private final MockMvcTester now = mvc(new ApiExceptionHandler());

	@Test
	void withTheCatchAllATypoInTheUrlIsA500() {
		assertThat(firstTry.get().uri("/notez")).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(now.get().uri("/notez")).hasStatus(HttpStatus.NOT_FOUND);
	}

	@Test
	void withTheCatchAllAWrongMethodIsA500() {
		assertThat(firstTry.delete().uri("/notes")).hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(now.delete().uri("/notes")).hasStatus(HttpStatus.METHOD_NOT_ALLOWED);
	}

	@Test
	void withTheCatchAllBrokenJsonIsA500() {
		assertThat(firstTry.post().uri("/notes").contentType(MediaType.APPLICATION_JSON).content("{\"text\":"))
				.hasStatus(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(now.post().uri("/notes").contentType(MediaType.APPLICATION_JSON).content("{\"text\":"))
				.hasStatus(HttpStatus.BAD_REQUEST);
	}

	@Test
	void wrappingAStringBodyBreaks() {
		MvcTestResult result = mvc(new WrapEverything()).get().uri("/greeting").exchange();

		assertThat(result.getUnresolvedException()).isNotNull();
		assertThat(result.getUnresolvedException()).rootCause().isInstanceOf(ClassCastException.class);
	}

}
