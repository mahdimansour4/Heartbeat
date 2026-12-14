package com.heartbeat.metrics.internal;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.heartbeat.account.api.OrganizationAccess;
import com.heartbeat.monitor.api.MonitorDirectory;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CheckResultService {

	/** Three rounds at the longest interval. Regions that stopped reporting disappear rather than look healthy. */
	private static final Duration LOOKBACK = Duration.ofMinutes(15);

	/** One short index scan per monitor, limited to the newest TimescaleDB chunks by the time condition. */
	private static final String LATEST = """
			SELECT r.monitor_id, r.region, r.time, r.success, r.status_code, r.response_time_ms, r.error
			FROM unnest(:monitorIds) AS m (id)
			CROSS JOIN LATERAL (
			    SELECT DISTINCT ON (region) * FROM check_results
			    WHERE monitor_id = m.id AND time > :since
			    ORDER BY region, time DESC
			) r
			ORDER BY r.monitor_id, r.region
			""";

	private final JdbcClient jdbc;

	private final OrganizationAccess access;

	private final MonitorDirectory monitors;

	private final Clock clock;

	CheckResultService(JdbcClient jdbc, OrganizationAccess access, MonitorDirectory monitors, Clock clock) {
		this.jdbc = jdbc;
		this.access = access;
		this.monitors = monitors;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<LatestCheckResult> latest(UUID orgId, UUID userId) {
		access.requireMember(orgId, userId);
		Set<UUID> monitorIds = monitors.idsIn(orgId);
		return jdbc.sql(LATEST)
			.param("monitorIds", monitorIds.toArray(UUID[]::new))
			.param("since", clock.instant().minus(LOOKBACK).atOffset(ZoneOffset.UTC))
			.query((row, index) -> new LatestCheckResult(row.getObject("monitor_id", UUID.class),
					row.getString("region"), row.getObject("time", OffsetDateTime.class).toInstant(),
					row.getBoolean("success"), row.getObject("status_code", Integer.class),
					row.getObject("response_time_ms", Integer.class),
					row.getString("error")))
			.list();
	}

}
