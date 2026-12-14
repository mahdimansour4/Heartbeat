package com.heartbeat.monitor.api;

import java.time.Instant;
import java.util.UUID;

/** @param settingsChangedAt when what is checked last changed; results of earlier checks no longer apply */
public record MonitorInfo(UUID id, UUID orgId, boolean enabled, Instant settingsChangedAt) {

}
