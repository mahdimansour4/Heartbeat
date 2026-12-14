package com.heartbeat.checker.internal;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

import com.heartbeat.checker.api.CheckCompleted;
import com.heartbeat.scheduler.api.CheckRequested;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

/**
 * Runs each check on its own virtual thread and acknowledges it once its result is published. The broker never sends
 * more unacknowledged messages than the prefetch count, which therefore caps the checks in flight: no pool or semaphore
 * needed, and whatever does not fit stays in the queue for other instances.
 */
@Component
@ConditionalOnBooleanProperty("heartbeat.checker.enabled")
class CheckRequestListener {

	private static final Executor VIRTUAL_THREADS = task -> Thread.ofVirtual().name("check").start(task);

	private final HttpChecker checker;

	private final RabbitTemplate rabbit;

	private final CheckerProperties properties;

	CheckRequestListener(HttpChecker checker, RabbitTemplate rabbit, CheckerProperties properties) {
		this.checker = checker;
		this.rabbit = rabbit;
		this.properties = properties;
	}

	@RabbitListener(queues = "#{checkRequestQueue.name}", containerFactory = "checkRequestContainerFactory")
	CompletableFuture<Void> onCheckRequested(CheckRequested request) {
		return CompletableFuture.runAsync(() -> check(request), VIRTUAL_THREADS);
	}

	private void check(CheckRequested request) {
		CheckOutcome outcome = checker.check(request.target(), request.timeoutMs(), request.expectedStatus());
		rabbit.convertAndSend(CheckCompleted.EXCHANGE, "",
				new CheckCompleted(request.monitorId(), request.scheduledAt(), properties.region(), outcome.success(),
						outcome.statusCode(), outcome.responseTimeMs(), outcome.error()));
	}

}
