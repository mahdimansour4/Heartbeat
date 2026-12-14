package com.heartbeat.monitor.internal;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.heartbeat.monitor.api.MonitorDirectory;
import com.heartbeat.monitor.api.MonitorInfo;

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

	@Override
	@Transactional(readOnly = true)
	public Optional<MonitorInfo> find(UUID monitorId) {
		return monitors.findInfo(monitorId);
	}

}
