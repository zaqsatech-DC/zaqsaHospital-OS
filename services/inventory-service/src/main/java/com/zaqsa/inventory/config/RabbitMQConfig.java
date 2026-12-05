package com.zaqsa.inventory.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.ExchangeBuilder;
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

    @Value("${zaqsa.inventory.rabbitmq.exchange:inventory.events}")
    private String inventoryExchangeName;

    @Value("${zaqsa.inventory.rabbitmq.routing-key.bed-released:housekeeping.bed.released}")
    private String bedReleasedRoutingKey;

    @Value("${zaqsa.inventory.rabbitmq.routing-key.cssd-recalled:cssd.cycle.recalled}")
    private String cssdRecalledRoutingKey;

    @Value("${zaqsa.inventory.rabbitmq.routing-key.blood-issued:bloodbank.unit.issued}")
    private String bloodIssuedRoutingKey;

    public static final String BED_RELEASED_QUEUE = "housekeeping.bed.released.queue";
    public static final String CSSD_RECALLED_QUEUE = "cssd.cycle.recalled.queue";
    public static final String BLOOD_ISSUED_QUEUE = "bloodbank.unit.issued.queue";

    @Bean
    public TopicExchange inventoryEventsExchange() {
        return ExchangeBuilder.topicExchange(inventoryExchangeName)
                .durable(true)
                .build();
    }

    @Bean
    public Queue bedReleasedQueue() {
        return QueueBuilder.durable(BED_RELEASED_QUEUE).build();
    }

    @Bean
    public Queue cssdRecalledQueue() {
        return QueueBuilder.durable(CSSD_RECALLED_QUEUE).build();
    }

    @Bean
    public Queue bloodIssuedQueue() {
        return QueueBuilder.durable(BLOOD_ISSUED_QUEUE).build();
    }

    @Bean
    public Binding bedReleasedBinding(Queue bedReleasedQueue, TopicExchange inventoryEventsExchange) {
        return BindingBuilder.bind(bedReleasedQueue)
                .to(inventoryEventsExchange)
                .with(bedReleasedRoutingKey);
    }

    @Bean
    public Binding cssdRecalledBinding(Queue cssdRecalledQueue, TopicExchange inventoryEventsExchange) {
        return BindingBuilder.bind(cssdRecalledQueue)
                .to(inventoryEventsExchange)
                .with(cssdRecalledRoutingKey);
    }

    @Bean
    public Binding bloodIssuedBinding(Queue bloodIssuedQueue, TopicExchange inventoryEventsExchange) {
        return BindingBuilder.bind(bloodIssuedQueue)
                .to(inventoryEventsExchange)
                .with(bloodIssuedRoutingKey);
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
