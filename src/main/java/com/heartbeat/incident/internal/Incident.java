package com.heartbeat.incident.internal;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "incidents")
class Incident {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	private UUID orgId;

	private UUID monitorId;

	private Instant startedAt;

	private Instant resolvedAt;

	private String cause;

	protected Incident() {
	}

	Incident(UUID orgId, UUID monitorId, Instant startedAt, String cause) {
		this.orgId = orgId;
		this.monitorId = monitorId;
		this.startedAt = startedAt;
		this.cause = cause;
	}

	void resolve(Instant at) {
		this.resolvedAt = at;
	}

	UUID getId() {
		return id;
	}

	UUID getOrgId() {
		return orgId;
	}

	UUID getMonitorId() {
		return monitorId;
	}

	Instant getStartedAt() {
		return startedAt;
	}

	Optional<Instant> getResolvedAt() {
		return Optional.ofNullable(resolvedAt);
	}

	String getCause() {
		return cause;
	}

}
