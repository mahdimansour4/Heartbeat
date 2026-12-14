package com.heartbeat.shared.error;

/** A request field broke a rule that annotations cannot express. Reported like any other validation error. */
public class InvalidFieldException extends RuntimeException {

	private final String field;

	public InvalidFieldException(String field, String message) {
		super(message);
		this.field = field;
	}

	public String getField() {
		return field;
	}

}
