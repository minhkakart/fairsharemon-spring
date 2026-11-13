package io.github.minhkakart.fairsharemon.api;

/** A failure the client is meant to see, with its stable code. */
public class AppException extends RuntimeException {

	private final ErrorCode code;

	public AppException(ErrorCode code) {
		super(code.name());
		this.code = code;
	}

	public ErrorCode code() {
		return code;
	}

}
