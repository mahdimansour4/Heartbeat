package com.heartbeat.monitor.internal;

/** Everything about a monitor that its users choose. */
record MonitorSettings(String name, MonitorType type, String target, int intervalSeconds, int timeoutMs,
		int expectedStatus, boolean enabled) {

}
