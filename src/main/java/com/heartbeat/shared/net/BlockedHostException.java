package com.heartbeat.shared.net;

/** The host must not be contacted. The message is safe to show to users: it never reveals the resolved address. */
public class BlockedHostException extends Exception {

	BlockedHostException(String message) {
		super(message);
	}

}
