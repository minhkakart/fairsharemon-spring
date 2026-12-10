package io.github.minhkakart.fairsharemon.api;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.hibernate.exception.SnapshotIsolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every exception into the envelope. ResponseEntityExceptionHandler already knows the right
 * status for each of Spring MVC's own exceptions (404 for an unknown URL, 405, 415, 400 for an
 * unreadable body...); this class only changes what the body looks like.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(AppException.class)
	ResponseEntity<Object> app(AppException ex) {
		return ResponseEntity.status(ex.code().status()).body(ApiResult.failure(ex.code()));
	}

	// Two transactions changed the same row (an @Version mismatch), or a row lock wasn't free in
	// time. Either way the request did nothing, and trying again may work: 409.
	@ExceptionHandler({ OptimisticLockingFailureException.class, PessimisticLockingFailureException.class })
	ResponseEntity<Object> conflict(Exception ex) {
		log.info("Conflict: {}", ex.getMessage());
		return ResponseEntity.status(ErrorCode.CONFLICT.status()).body(ApiResult.failure(ErrorCode.CONFLICT));
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Object> unexpected(Exception ex) {
		if (changedSinceRead(ex)) {
			log.info("Conflict: {}", ex.getMessage());
			return ResponseEntity.status(ErrorCode.CONFLICT.status()).body(ApiResult.failure(ErrorCode.CONFLICT));
		}
		log.error("Unhandled exception", ex);
		return ResponseEntity.status(ErrorCode.INTERNAL_ERROR.status())
				.body(ApiResult.failure(ErrorCode.INTERNAL_ERROR));
	}

	/**
	 * MariaDB's error 1020, "Record has changed since last read": with innodb_snapshot_isolation
	 * (on in 11.7), a locking read or an UPDATE of a row that another transaction changed after this
	 * one's first read is refused. Spring has no specific exception for it, so it arrives wrapped.
	 */
	private static boolean changedSinceRead(Throwable ex) {
		for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
			if (cause instanceof SnapshotIsolationException) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		Map<String, List<String>> fields = ex.getBindingResult().getFieldErrors().stream()
				.collect(Collectors.groupingBy(FieldError::getField, LinkedHashMap::new,
						Collectors.mapping(FieldError::getDefaultMessage, Collectors.toList())));
		return ResponseEntity.status(status).headers(headers)
				.body(ApiResult.failure(ErrorCode.VALIDATION_FAILED, fields));
	}

	// Every other Spring MVC exception ends here, with the status Spring chose for it.
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		return ResponseEntity.status(statusCode).headers(headers)
				.body(ApiResult.failure(ErrorCode.forStatus(statusCode)));
	}

}
