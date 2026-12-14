package com.heartbeat.monitor.api;

import java.time.Instant;
import java.util.UUID;

/** A claimed monitor with what is needed to check it. The claim time identifies this particular check. */
public record DueMonitor(UUID id, Instant claimedAt, String target, int timeoutMs, int expectedStatus) {

}
