package com.heartbeat.checker.api;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * One region finished one check. May be delivered more than once; monitor, time and region identify duplicates.
 *
 * @param statusCode absent when no response arrived
 * @param responseTimeMs time until the response headers arrived, absent when none did
 * @param error why the check failed, absent on success
 */
public record CheckCompleted(UUID monitorId, Instant scheduledAt, String region, boolean success,
		@Nullable Integer statusCode, @Nullable Integer responseTimeMs, @Nullable String error) {

	/** A fanout exchange. */
	public static final String EXCHANGE = "heartbeat.check-completed";

}
