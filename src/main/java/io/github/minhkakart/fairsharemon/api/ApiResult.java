package io.github.minhkakart.fairsharemon.api;

import java.util.List;
import java.util.Map;

/**
 * Every response under /api has this shape: {"data": ..., "isSuccess": true, "error": null}, or
 * data null, isSuccess false and an error. The HTTP status still says what happened.
 */
public record ApiResult<T>(T data, boolean isSuccess, ApiError error) {

	public static <T> ApiResult<T> success(T data) {
		return new ApiResult<>(data, true, null);
	}

	public static ApiResult<Void> failure(ErrorCode code) {
		return failure(code, null);
	}

	public static ApiResult<Void> failure(ErrorCode code, Map<String, List<String>> fields) {
		return new ApiResult<>(null, false, new ApiError(code.code(), code.message(), fields));
	}

}
