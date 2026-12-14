package com.heartbeat.shared.error;

/** For callers who may see a resource but not change it. If they may not even see it, use {@link NotFoundException}. */
public class ForbiddenException extends RuntimeException {

	public ForbiddenException(String message) {
		super(message);
	}

}
