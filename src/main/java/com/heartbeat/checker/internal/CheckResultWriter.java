package com.heartbeat.checker.internal;

import java.sql.Types;
import java.time.ZoneOffset;
import java.util.List;

import com.heartbeat.checker.api.CheckCompleted;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Stores results in batches. A batch is acknowledged only after it is written, so a crash means it is delivered again;
 * the primary key then discards what was already stored.
 */
@Component
class CheckResultWriter {

	private static final String INSERT = """
			INSERT INTO check_results (time, monitor_id, region, success, status_code, response_time_ms, error)
			VALUES (?, ?, ?, ?, ?, ?, ?)
			ON CONFLICT DO NOTHING
			""";

	private final JdbcTemplate jdbc;

	CheckResultWriter(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@RabbitListener(queues = CheckerMessaging.RESULT_QUEUE, containerFactory = "checkResultContainerFactory")
	void onCheckCompleted(List<CheckCompleted> results) {
		jdbc.batchUpdate(INSERT, results, results.size(), (statement, result) -> {
			statement.setObject(1, result.scheduledAt().atOffset(ZoneOffset.UTC));
			statement.setObject(2, result.monitorId());
			statement.setString(3, result.region());
			statement.setBoolean(4, result.success());
			statement.setObject(5, result.statusCode(), Types.INTEGER);
			statement.setObject(6, result.responseTimeMs(), Types.INTEGER);
			statement.setString(7, result.error());
		});
	}

}
