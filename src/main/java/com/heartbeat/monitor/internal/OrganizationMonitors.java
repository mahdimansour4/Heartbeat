package com.heartbeat.monitor.internal;

import java.util.Set;
import java.util.UUID;

import com.heartbeat.monitor.api.MonitorDirectory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrganizationMonitors implements MonitorDirectory {

	private final MonitorRepository monitors;

	OrganizationMonitors(MonitorRepository monitors) {
		this.monitors = monitors;
	}

	@Override
	@Transactional(readOnly = true)
	public Set<UUID> idsIn(UUID orgId) {
		return monitors.findIdsByOrgId(orgId);
	}

}
