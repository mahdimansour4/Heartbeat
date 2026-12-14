package com.heartbeat.monitor.api;

import java.util.UUID;

/**
 * What a monitor checks has changed, or it was paused or resumed, so earlier results no longer apply. Renaming a monitor
 * does not count. Published inside the transaction that makes the change.
 */
public record MonitorReconfigured(UUID monitorId, boolean enabled) {

}
