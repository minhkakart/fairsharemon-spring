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
	CONFLICT(1005, HttpStatus.CONFLICT, "Someone else changed this at the same moment. Reload and try again."),

	// 3xxx: members
	MEMBER_NOT_FOUND(3000, HttpStatus.NOT_FOUND, "Member not found."),
	OWNER_REPRESENTATIVE_NOT_DELETABLE(3001, HttpStatus.BAD_REQUEST, "The ledger owner can't be deleted."),

	// 4xxx: categories
	CATEGORY_NOT_FOUND(4000, HttpStatus.NOT_FOUND, "Category not found."),
	CATEGORY_NAME_DUPLICATE(4001, HttpStatus.BAD_REQUEST, "A category with this name already exists."),
	DEFAULT_CATEGORY_NOT_DELETABLE(4002, HttpStatus.BAD_REQUEST,
			"The default category can't be deleted. Make another category the default first."),

	// 5xxx: tags
	TAG_NOT_FOUND(5000, HttpStatus.NOT_FOUND, "Tag not found."),
	TAG_NAME_DUPLICATE(5001, HttpStatus.BAD_REQUEST, "A tag with this name already exists."),

	// 6xxx: expenses
	EXPENSE_NOT_FOUND(6000, HttpStatus.NOT_FOUND, "Expense not found."),
	EXPENSE_PAYER_INVALID(6001, HttpStatus.BAD_REQUEST, "The payer is not an active member of this ledger."),
	EXPENSE_CATEGORY_INVALID(6002, HttpStatus.BAD_REQUEST, "The category is not an active category of this ledger."),
	EXPENSE_TAG_INVALID(6003, HttpStatus.BAD_REQUEST, "A tag is not an active tag of this ledger."),

	// 7xxx: shares
	SHARE_NOT_FOUND(7000, HttpStatus.NOT_FOUND, "Share not found."),
	SHARE_MEMBER_INVALID(7001, HttpStatus.BAD_REQUEST, "The member is not an active member of this ledger."),
	OWNER_REPRESENTATIVE_SHARE_NOT_DELETABLE(7002, HttpStatus.BAD_REQUEST,
			"The ledger owner's share is part of every expense and can't be removed."),
	DUPLICATE_SHARE_MEMBER(7003, HttpStatus.BAD_REQUEST, "This member already has a share in this expense."),

	// 9xxx: events
	EVENT_NOT_FOUND(9000, HttpStatus.NOT_FOUND, "Event not found."),
	EVENT_CLOSED(9001, HttpStatus.BAD_REQUEST, "The event is closed: its expenses can no longer change."),
	EXPENSE_TIME_OUT_OF_EVENT_RANGE(9002, HttpStatus.BAD_REQUEST, "The expense time is outside the event's dates."),
	EVENT_RANGE_EXCLUDES_ASSIGNED_EXPENSES(9003, HttpStatus.BAD_REQUEST,
			"The new dates would leave some of the event's expenses outside it.");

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
