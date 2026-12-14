package com.heartbeat.scheduler.internal;

import com.heartbeat.scheduler.api.CheckRequested;

import org.springframework.amqp.core.FanoutExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class SchedulerMessaging {

	@Bean
	FanoutExchange checkRequestedExchange() {
		return new FanoutExchange(CheckRequested.EXCHANGE);
	}

}
