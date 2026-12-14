package com.heartbeat.monitor.api;

import java.util.Set;
import java.util.UUID;

public interface MonitorDirectory {

	/** Does not check who is asking; callers authorize access to the organization first. */
	Set<UUID> idsIn(UUID orgId);

}
