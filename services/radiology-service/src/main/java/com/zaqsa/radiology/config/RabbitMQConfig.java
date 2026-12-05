package com.zaqsa.radiology.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String RADIOLOGY_EVENTS_EXCHANGE = "zaqsa.radiology.events";
    public static final String RK_RADIOLOGY_REPORT_RELEASED = "radiology.report.released";
    public static final String QUEUE_RADIOLOGY_REPORT_RELEASED = "radiology.report.released";

    @Bean
    public TopicExchange radiologyEventsExchange() {
        return new TopicExchange(RADIOLOGY_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    public Queue radiologyReportReleasedQueue() {
        return new Queue(QUEUE_RADIOLOGY_REPORT_RELEASED, true);
    }

    @Bean
    public Binding radiologyReportReleasedBinding(Queue radiologyReportReleasedQueue,
                                                  TopicExchange radiologyEventsExchange) {
        return BindingBuilder
            .bind(radiologyReportReleasedQueue)
            .to(radiologyEventsExchange)
            .with(RK_RADIOLOGY_REPORT_RELEASED);
    }

    @Bean
    public Jackson2JsonMessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory,
                                         Jackson2JsonMessageConverter converter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(converter);
        return template;
    }
}
