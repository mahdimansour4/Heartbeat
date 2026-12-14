package com.heartbeat.checker.internal;

import java.time.Duration;

import com.heartbeat.checker.api.CheckCompleted;
import com.heartbeat.scheduler.api.CheckRequested;

import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.rabbitmq.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CheckerProperties.class)
class CheckerMessaging {

	static final String RESULT_QUEUE = CheckCompleted.EXCHANGE + ".store";

	/** The shortest check interval: anything older has been superseded by a newer request for the same monitor. */
	private static final Duration REQUEST_TTL = Duration.ofSeconds(30);

	private static final int RESULT_BATCH_SIZE = 500;

	private static final long RESULT_BATCH_WAIT_MS = 500;

	/** One queue per region. Requests expire, so checkers returning from an outage do not work through a backlog. */
	@Bean
	@ConditionalOnBooleanProperty("heartbeat.checker.enabled")
	Queue checkRequestQueue(CheckerProperties properties) {
		return QueueBuilder.durable(CheckRequested.EXCHANGE + "." + properties.region())
			.ttl((int) REQUEST_TTL.toMillis())
			.build();
	}

	@Bean
	@ConditionalOnBooleanProperty("heartbeat.checker.enabled")
	Binding checkRequestBinding(@Qualifier("checkRequestQueue") Queue queue,
			@Qualifier("checkRequestedExchange") FanoutExchange exchange) {
		return BindingBuilder.bind(queue).to(exchange);
	}

	@Bean
	FanoutExchange checkCompletedExchange() {
		return new FanoutExchange(CheckCompleted.EXCHANGE);
	}

	@Bean
	Queue checkResultQueue() {
		return QueueBuilder.durable(RESULT_QUEUE).build();
	}

	@Bean
	Binding checkResultBinding(@Qualifier("checkResultQueue") Queue queue,
			@Qualifier("checkCompletedExchange") FanoutExchange exchange) {
		return BindingBuilder.bind(queue).to(exchange);
	}

	@Bean
	SimpleRabbitListenerContainerFactory checkRequestContainerFactory(
			SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory,
			CheckerProperties properties) {
		SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
		configurer.configure(factory, connectionFactory);
		factory.setAcknowledgeMode(AcknowledgeMode.MANUAL); // acknowledged when the listener's future completes
		factory.setPrefetchCount(properties.maxConcurrentChecks());
		return factory;
	}

	@Bean
	SimpleRabbitListenerContainerFactory checkResultContainerFactory(
			SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
		SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
		configurer.configure(factory, connectionFactory);
		factory.setBatchListener(true);
		factory.setConsumerBatchEnabled(true);
		factory.setBatchSize(RESULT_BATCH_SIZE);
		factory.setBatchReceiveTimeout(RESULT_BATCH_WAIT_MS);
		factory.setPrefetchCount(RESULT_BATCH_SIZE);
		return factory;
	}

}
