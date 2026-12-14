package com.heartbeat.scheduler.api;

import java.time.Instant;
import java.util.UUID;

/**
 * A monitor is due. Every region receives its own copy through {@link #EXCHANGE}.
 *
 * @param scheduledAt identifies this check together with the monitor, so duplicates can be recognized
 */
public record CheckRequested(UUID monitorId, Instant scheduledAt, String target, int timeoutMs, int expectedStatus) {

	/** A fanout exchange. */
	public static final String EXCHANGE = "heartbeat.check-requested";

}
