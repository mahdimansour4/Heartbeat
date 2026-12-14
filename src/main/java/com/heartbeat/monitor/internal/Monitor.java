package com.heartbeat.monitor.internal;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "monitors")
class Monitor {

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	private UUID orgId;

	private String name;

	@Enumerated(EnumType.STRING)
	private MonitorType type;

	private String target;

	private int intervalSeconds;

	private int timeoutMs;

	private int expectedStatus;

	private boolean enabled;

	private Instant createdAt;

	private Instant nextCheckAt;

	private Instant settingsChangedAt;

	protected Monitor() {
	}

	Monitor(UUID orgId, MonitorSettings settings, Instant createdAt) {
		this.orgId = orgId;
		this.createdAt = createdAt;
		this.settingsChangedAt = createdAt;
		apply(settings, createdAt);
	}

	/**
	 * New settings are checked right away, so users see whether they work without waiting for an interval.
	 * @return whether results of earlier checks stop applying
	 */
	final boolean apply(MonitorSettings settings, Instant now) {
		boolean checkChanges = id != null && !getSettings().checksTheSameAs(settings);
		if (checkChanges) {
			this.settingsChangedAt = now;
		}
		this.nextCheckAt = now;
		this.name = settings.name();
		this.type = settings.type();
		this.target = settings.target();
		this.intervalSeconds = settings.intervalSeconds();
		this.timeoutMs = settings.timeoutMs();
		this.expectedStatus = settings.expectedStatus();
		this.enabled = settings.enabled();
		return checkChanges;
	}

	UUID getId() {
		return id;
	}

	MonitorSettings getSettings() {
		return new MonitorSettings(name, type, target, intervalSeconds, timeoutMs, expectedStatus, enabled);
	}

}
