package com.heartbeat.shared.messaging;

import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

	/** JSON instead of Java serialization, which is brittle across versions and unsafe to read from the network. */
	@Bean
	MessageConverter messageConverter() {
		return new JacksonJsonMessageConverter();
	}

}
