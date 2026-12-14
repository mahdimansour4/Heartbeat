package com.heartbeat.monitor.internal;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import com.heartbeat.monitor.api.DueMonitor;
import com.heartbeat.monitor.api.DueMonitors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Uses the monitors table as a work queue. */
@Service
class MonitorQueue implements DueMonitors {

	/**
	 * SKIP LOCKED makes concurrent schedulers pass over each other's rows instead of waiting for them. MATERIALIZED
	 * guarantees the locking query runs once; inlined, the planner may repeat it and claim more than the limit.
	 * <p>
	 * The next time advances in whole intervals from the previous one, not from now. Otherwise every monitor that came
	 * due during an outage would be checked in the same second from then on.
	 */
	private static final String CLAIM = """
			WITH due AS MATERIALIZED (
			    SELECT id FROM monitors
			    WHERE enabled AND next_check_at <= :now
			    ORDER BY next_check_at
			    LIMIT :limit
			    FOR UPDATE SKIP LOCKED
			)
			UPDATE monitors m
			SET next_check_at = m.next_check_at + make_interval(secs => m.interval_seconds
			    * (1 + floor(extract(epoch FROM :now - m.next_check_at) / m.interval_seconds))::double precision)
			FROM due
			WHERE m.id = due.id
			RETURNING m.id, m.target, m.timeout_ms, m.expected_status
			""";

	private final JdbcClient jdbc;

	private final Clock clock;

	MonitorQueue(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Override
	@Transactional
	public List<DueMonitor> claim(int limit) {
		// The database keeps microseconds, so finer precision would not survive a round trip
		Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
		return jdbc.sql(CLAIM)
			.param("now", now.atOffset(ZoneOffset.UTC))
			.param("limit", limit)
			.query((row, index) -> new DueMonitor(row.getObject("id", UUID.class), now, row.getString("target"),
					row.getInt("timeout_ms"), row.getInt("expected_status")))
			.list();
	}

}
