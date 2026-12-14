package com.heartbeat.checker.internal;

import org.jspecify.annotations.Nullable;

record CheckOutcome(boolean success, @Nullable Integer statusCode, @Nullable Integer responseTimeMs,
		@Nullable String error) {

	static CheckOutcome responded(int expectedStatus, int actualStatus, int responseTimeMs) {
		boolean success = actualStatus == expectedStatus;
		String error = success ? null : "Expected status %d but got %d".formatted(expectedStatus, actualStatus);
		return new CheckOutcome(success, actualStatus, responseTimeMs, error);
	}

	static CheckOutcome failed(String error) {
		return new CheckOutcome(false, null, null, error);
	}

}
