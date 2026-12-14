package com.heartbeat.incident.api;

import java.time.Instant;
import java.util.UUID;

/** An incident is over. Published inside the transaction that resolves it. */
public record IncidentResolved(UUID incidentId, UUID orgId, UUID monitorId, Instant resolvedAt, String reason) {

}
