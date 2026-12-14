package com.heartbeat.monitor.api;

import java.util.List;

public interface DueMonitors {

	/**
	 * Takes up to {@code limit} monitors that are due and moves them to their next check time. Safe to call from
	 * several instances at once: no monitor is handed out twice for the same slot.
	 */
	List<DueMonitor> claim(int limit);

}
