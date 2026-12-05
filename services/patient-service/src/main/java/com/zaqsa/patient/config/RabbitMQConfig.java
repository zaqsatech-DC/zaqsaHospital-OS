package com.zaqsa.patient.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${zaqsa.patient.rabbitmq.exchange:patient.events}")
    private String patientExchangeName;

    @Value("${zaqsa.patient.rabbitmq.routing-key.registered:patient.registered}")
    private String registeredRoutingKey;

    @Value("${zaqsa.patient.rabbitmq.routing-key.updated:patient.updated}")
    private String updatedRoutingKey;

    public static final String PATIENT_REGISTERED_QUEUE = "patient.registered.queue";
    public static final String PATIENT_UPDATED_QUEUE = "patient.updated.queue";

    @Bean
    public TopicExchange patientEventsExchange() {
        return ExchangeBuilder.topicExchange(patientExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public Queue patientRegisteredQueue() {
        return QueueBuilder.durable(PATIENT_REGISTERED_QUEUE).build();
    }

    @Bean
    public Queue patientUpdatedQueue() {
        return QueueBuilder.durable(PATIENT_UPDATED_QUEUE).build();
    }

    @Bean
    public Binding patientRegisteredBinding(Queue patientRegisteredQueue, TopicExchange patientEventsExchange) {
        return BindingBuilder.bind(patientRegisteredQueue)
                .to(patientEventsExchange)
                .with(registeredRoutingKey);
    }

    @Bean
    public Binding patientUpdatedBinding(Queue patientUpdatedQueue, TopicExchange patientEventsExchange) {
        return BindingBuilder.bind(patientUpdatedQueue)
                .to(patientEventsExchange)
                .with(updatedRoutingKey);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         MessageConverter jackson2JsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jackson2JsonMessageConverter);
        template.setMandatory(true);
        return template;
    }
}
