package com.heartbeat.monitor.api;

import java.util.UUID;

/** Published inside the deleting transaction, just before the row goes away. */
public record MonitorDeleted(UUID monitorId) {

}
