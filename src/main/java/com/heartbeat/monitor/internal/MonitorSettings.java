package com.heartbeat.monitor.internal;

/** Everything about a monitor that its users choose. */
record MonitorSettings(String name, MonitorType type, String target, int intervalSeconds, int timeoutMs,
		int expectedStatus, boolean enabled) {

	/** Ignores the name and interval, which do not affect whether a check succeeds. */
	boolean checksTheSameAs(MonitorSettings other) {
		return type == other.type && target.equals(other.target) && timeoutMs == other.timeoutMs
				&& expectedStatus == other.expectedStatus && enabled == other.enabled;
	}

}
