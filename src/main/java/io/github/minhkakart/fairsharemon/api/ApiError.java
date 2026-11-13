package io.github.minhkakart.fairsharemon.api;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/** The error part of the envelope. fields is only present for validation errors. */
public record ApiError(
		int code,
		String message,
		@JsonInclude(JsonInclude.Include.NON_NULL) Map<String, List<String>> fields) {
}
