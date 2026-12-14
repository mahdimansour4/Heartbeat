package com.heartbeat.metrics.internal;

import java.time.Instant;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

record LatestCheckResult(UUID monitorId, String region, Instant time, boolean success,
		@Nullable Integer statusCode, @Nullable Integer responseTimeMs, @Nullable String error) {

}
