package io.github.minhkakart.fairsharemon.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

/**
 * Stable error codes sent in the envelope. The numbers are part of the API contract: never
 * renumber one, only add new ones. 1xxx is shared infrastructure; each feature gets its own block.
 */
public enum ErrorCode {

	INTERNAL_ERROR(1000, HttpStatus.INTERNAL_SERVER_ERROR, "A system error has occurred. Please try again later."),
	VALIDATION_FAILED(1001, HttpStatus.BAD_REQUEST, "The submitted data is invalid."),
	UNAUTHORIZED(1002, HttpStatus.UNAUTHORIZED, "You need to sign in."),
	NOT_FOUND(1003, HttpStatus.NOT_FOUND, "Not found."),
	FORBIDDEN(1004, HttpStatus.FORBIDDEN, "You are not allowed to do this."),

	// 3xxx: members
	MEMBER_NOT_FOUND(3000, HttpStatus.NOT_FOUND, "Member not found."),

	// 6xxx: expenses
	EXPENSE_NOT_FOUND(6000, HttpStatus.NOT_FOUND, "Expense not found.");

	private final int code;

	private final HttpStatus status;

	private final String message;

	ErrorCode(int code, HttpStatus status, String message) {
		this.code = code;
		this.status = status;
		this.message = message;
	}

	public int code() {
		return code;
	}

	public HttpStatus status() {
		return status;
	}

	public String message() {
		return message;
	}

	/** The code for an error Spring MVC raised itself, from the status it chose. */
	public static ErrorCode forStatus(HttpStatusCode status) {
		return switch (status.value()) {
			case 401 -> UNAUTHORIZED;
			case 403 -> FORBIDDEN;
			case 404 -> NOT_FOUND;
			default -> status.is4xxClientError() ? VALIDATION_FAILED : INTERNAL_ERROR;
		};
	}

}
