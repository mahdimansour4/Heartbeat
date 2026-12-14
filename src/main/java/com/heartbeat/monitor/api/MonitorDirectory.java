package com.heartbeat.monitor.api;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface MonitorDirectory {

	/** Does not check who is asking; callers authorize access to the organization first. */
	Set<UUID> idsIn(UUID orgId);

	/** Empty once the monitor is deleted. */
	Optional<MonitorInfo> find(UUID monitorId);

}
