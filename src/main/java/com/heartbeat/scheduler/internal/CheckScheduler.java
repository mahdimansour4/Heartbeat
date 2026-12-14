package com.heartbeat.scheduler.internal;

import java.util.List;

import com.heartbeat.monitor.api.DueMonitor;
import com.heartbeat.monitor.api.DueMonitors;
import com.heartbeat.scheduler.api.CheckRequested;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Sends due monitors to the checkers. The claim commits before anything is sent, so a crash in between skips one check
 * until the next interval. Sending first could run the same check twice instead.
 */
@Component
class CheckScheduler {

	static final int BATCH_SIZE = 500;

	private final DueMonitors dueMonitors;

	private final RabbitTemplate rabbit;

	CheckScheduler(DueMonitors dueMonitors, RabbitTemplate rabbit) {
		this.dueMonitors = dueMonitors;
		this.rabbit = rabbit;
	}

	void requestDueChecks() {
		List<DueMonitor> claimed;
		do {
			claimed = dueMonitors.claim(BATCH_SIZE);
			claimed.forEach(this::request);
		}
		while (claimed.size() == BATCH_SIZE);
	}

	private void request(DueMonitor monitor) {
		rabbit.convertAndSend(CheckRequested.EXCHANGE, "", new CheckRequested(monitor.id(), monitor.claimedAt(),
				monitor.target(), monitor.timeoutMs(), monitor.expectedStatus()));
	}

}
