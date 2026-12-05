package com.zaqsa.lab.config;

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

    @Value("${zaqsa.lab.rabbitmq.exchange:zaqsa.events}")
    private String exchangeName;

    @Value("${zaqsa.lab.rabbitmq.result-released-queue:lab.result.released}")
    private String resultReleasedQueueName;

    @Value("${zaqsa.lab.rabbitmq.critical-alert-queue:clinical.critical.alert}")
    private String criticalAlertQueueName;

    @Bean
    public TopicExchange zaqsaEventsExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue labResultReleasedQueue() {
        return new Queue(resultReleasedQueueName, true);
    }

    @Bean
    public Queue criticalAlertQueue() {
        return new Queue(criticalAlertQueueName, true);
    }

    @Bean
    public Binding labResultReleasedBinding(Queue labResultReleasedQueue, TopicExchange zaqsaEventsExchange) {
        return BindingBuilder.bind(labResultReleasedQueue)
                .to(zaqsaEventsExchange)
                .with(resultReleasedQueueName);
    }

    @Bean
    public Binding criticalAlertBinding(Queue criticalAlertQueue, TopicExchange zaqsaEventsExchange) {
        return BindingBuilder.bind(criticalAlertQueue)
                .to(zaqsaEventsExchange)
                .with(criticalAlertQueueName);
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
