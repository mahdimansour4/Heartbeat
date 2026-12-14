package com.heartbeat.scheduler.internal;

import java.util.concurrent.TimeUnit;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Can be switched off for instances that only run checks, and for tests that trigger the scheduler themselves. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("heartbeat.scheduler.enabled")
class SchedulerTrigger {

	private final CheckScheduler scheduler;

	SchedulerTrigger(CheckScheduler scheduler) {
		this.scheduler = scheduler;
	}

	@Scheduled(fixedDelay = 1, timeUnit = TimeUnit.SECONDS)
	void tick() {
		scheduler.requestDueChecks();
	}

}
