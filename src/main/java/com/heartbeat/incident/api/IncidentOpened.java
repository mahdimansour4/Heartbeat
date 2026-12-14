package com.heartbeat.incident.api;

import java.time.Instant;
import java.util.UUID;

/** Enough regions agreed that a monitor is down. Published inside the transaction that opens the incident. */
public record IncidentOpened(UUID incidentId, UUID orgId, UUID monitorId, Instant startedAt, String cause) {

}
