package com.heartbeat.monitor.internal;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import com.heartbeat.account.api.OrganizationAccess;
import com.heartbeat.shared.error.NotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Writes check permission first, so outsiders cannot use validation to probe DNS. They then validate outside any
 * transaction, so a slow DNS server cannot tie up the database connection pool.
 */
@Service
class MonitorService {

	private final MonitorRepository monitors;

	private final MonitorValidator validator;

	private final OrganizationAccess access;

	private final TransactionTemplate transaction;

	private final Clock clock;

	MonitorService(MonitorRepository monitors, MonitorValidator validator, OrganizationAccess access,
			TransactionTemplate transaction, Clock clock) {
		this.monitors = monitors;
		this.validator = validator;
		this.access = access;
		this.transaction = transaction;
		this.clock = clock;
	}

	public Monitor create(UUID orgId, UUID userId, MonitorSettings settings) {
		access.requireAdmin(orgId, userId);
		validator.validate(settings);
		return transaction.execute(status -> monitors.save(new Monitor(orgId, settings, clock.instant())));
	}

	public Monitor update(UUID orgId, UUID userId, UUID monitorId, MonitorSettings settings) {
		access.requireAdmin(orgId, userId);
		validator.validate(settings);
		return transaction.execute(status -> {
			Monitor monitor = find(orgId, monitorId);
			monitor.apply(settings, clock.instant());
			return monitor;
		});
	}

	@Transactional
	public void delete(UUID orgId, UUID userId, UUID monitorId) {
		access.requireAdmin(orgId, userId);
		if (monitors.deleteByIdAndOrgId(monitorId, orgId) == 0) {
			throw notFound();
		}
	}

	@Transactional(readOnly = true)
	public List<Monitor> list(UUID orgId, UUID userId) {
		access.requireMember(orgId, userId);
		return monitors.findAllByOrgIdOrderByName(orgId);
	}

	@Transactional(readOnly = true)
	public Monitor get(UUID orgId, UUID userId, UUID monitorId) {
		access.requireMember(orgId, userId);
		return find(orgId, monitorId);
	}

	private Monitor find(UUID orgId, UUID monitorId) {
		return monitors.findByIdAndOrgId(monitorId, orgId).orElseThrow(MonitorService::notFound);
	}

	private static NotFoundException notFound() {
		return new NotFoundException("Monitor not found");
	}

}
