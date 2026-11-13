package io.github.minhkakart.fairsharemon.api;

import io.github.minhkakart.fairsharemon.FairsharemonSpringApplication;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.AbstractJacksonHttpMessageConverter;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Wraps what our controllers return into ApiResult, so they can keep returning plain records.
 * Limited to this application's own controllers, and to JSON: a String body is written by a
 * different converter, which cannot write an ApiResult.
 */
@RestControllerAdvice(basePackageClasses = FairsharemonSpringApplication.class)
public class ApiResponseWrapper implements ResponseBodyAdvice<Object> {

	@Override
	public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
		return AbstractJacksonHttpMessageConverter.class.isAssignableFrom(converterType);
	}

	@Override
	public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
			Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request,
			ServerHttpResponse response) {
		if (body instanceof ApiResult<?>) {
			return body; // already an envelope, from ApiExceptionHandler
		}
		if (response instanceof ServletServerHttpResponse servlet && servlet.getServletResponse().getStatus() >= 300) {
			return body; // never label an error as isSuccess: true
		}
		return ApiResult.success(body);
	}

}
