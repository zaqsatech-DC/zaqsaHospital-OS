package com.zaqsa.ipd.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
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

    @Value("${ipd.rabbitmq.exchange:ipd.exchange}")
    private String exchangeName;

    @Value("${ipd.rabbitmq.routing-key.bed-status:ipd.bed.status}")
    private String bedStatusRoutingKey;

    @Value("${ipd.rabbitmq.routing-key.housekeeping:ipd.housekeeping.task}")
    private String housekeepingRoutingKey;

    @Bean
    public TopicExchange ipdExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue bedStatusQueue() {
        return new Queue("ipd.bed.status.queue", true);
    }

    @Bean
    public Queue housekeepingQueue() {
        return new Queue("ipd.housekeeping.task.queue", true);
    }

    @Bean
    public Binding bedStatusBinding(Queue bedStatusQueue, TopicExchange ipdExchange) {
        return BindingBuilder.bind(bedStatusQueue).to(ipdExchange).with(bedStatusRoutingKey);
    }

    @Bean
    public Binding housekeepingBinding(Queue housekeepingQueue, TopicExchange ipdExchange) {
        return BindingBuilder.bind(housekeepingQueue).to(ipdExchange).with(housekeepingRoutingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        return template;
    }
}
