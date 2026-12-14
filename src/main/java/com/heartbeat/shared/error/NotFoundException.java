package com.heartbeat.shared.error;

/** Also thrown when a resource exists but the caller may not see it, so its existence is not leaked. */
public class NotFoundException extends RuntimeException {

	public NotFoundException(String message) {
		super(message);
	}

}
