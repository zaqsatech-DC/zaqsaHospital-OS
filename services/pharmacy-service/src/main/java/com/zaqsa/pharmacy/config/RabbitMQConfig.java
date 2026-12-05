package com.zaqsa.pharmacy.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Value("${pharmacy.rabbitmq.exchange:zaqsa.events}")
    private String exchangeName;

    @Value("${pharmacy.rabbitmq.queues.medication-orders-created:medication.orders.created}")
    private String medicationOrdersQueueName;

    @Value("${pharmacy.rabbitmq.queues.charge-posted:billing.charge.posted}")
    private String chargePostedQueueName;

    @Value("${pharmacy.rabbitmq.routing-keys.medication-orders-created:medication.orders.created}")
    private String medicationOrdersRoutingKey;

    @Value("${pharmacy.rabbitmq.routing-keys.charge-posted:charge.posted}")
    private String chargePostedRoutingKey;

    @Bean
    public TopicExchange zaqsaEventsExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue medicationOrdersCreatedQueue() {
        return QueueBuilder.durable(medicationOrdersQueueName).build();
    }

    @Bean
    public Queue chargePostedQueue() {
        return QueueBuilder.durable(chargePostedQueueName).build();
    }

    @Bean
    public Binding medicationOrdersBinding(Queue medicationOrdersCreatedQueue, TopicExchange zaqsaEventsExchange) {
        return BindingBuilder.bind(medicationOrdersCreatedQueue)
                .to(zaqsaEventsExchange)
                .with(medicationOrdersRoutingKey);
    }

    @Bean
    public Binding chargePostedBinding(Queue chargePostedQueue, TopicExchange zaqsaEventsExchange) {
        return BindingBuilder.bind(chargePostedQueue)
                .to(zaqsaEventsExchange)
                .with(chargePostedRoutingKey);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        return template;
    }
}
