package com.heartbeat.incident.internal;

import com.heartbeat.checker.api.CheckCompleted;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(IncidentProperties.class)
class IncidentMessaging {

	/** Its own queue, so a slow incident engine holds up neither the storing of results nor the checks. */
	static final String QUEUE = CheckCompleted.EXCHANGE + ".incidents";

	@Configuration(proxyBeanMethods = false)
	@ConditionalOnBooleanProperty("heartbeat.incident.enabled")
	static class Listening {

		private final IncidentDetector detector;

		Listening(IncidentDetector detector) {
			this.detector = detector;
		}

		/** Declares the exchange as well: repeating a declaration is harmless, and the checker need not start first. */
		@Bean
		Declarables incidentResultTopology() {
			FanoutExchange exchange = new FanoutExchange(CheckCompleted.EXCHANGE);
			Queue queue = QueueBuilder.durable(QUEUE).build();
			return new Declarables(exchange, queue, BindingBuilder.bind(queue).to(exchange));
		}

		/** Consumers work in parallel and may reorder results, which the detector tolerates. */
		@RabbitListener(queues = QUEUE, concurrency = "4")
		void onCheckCompleted(CheckCompleted result) {
			detector.process(result);
		}

	}

}
