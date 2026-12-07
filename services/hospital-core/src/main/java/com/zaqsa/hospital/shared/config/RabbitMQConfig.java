package com.zaqsa.hospital.shared.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

/**
 * Unified RabbitMQ topology covering exchanges, queues, and bindings previously split
 * across the individual microservices. Safe when RabbitMQ is offline.
 */
@Configuration
public class RabbitMQConfig {

    // Shared ZAQSA event exchange (Lab, Pharmacy, Notification, AI)
    public static final String ZAQSA_EVENTS_EXCHANGE = "zaqsa.events";
    public static final String RK_MEDICATION_ORDERS_CREATED = "medication.orders.created";
    public static final String RK_CHARGE_POSTED = "charge.posted";
    public static final String RK_LAB_RESULT_RELEASED = "lab.result.released";
    public static final String RK_CLINICAL_CRITICAL_ALERT = "clinical.critical.alert";
    public static final String QUEUE_MEDICATION_ORDERS_CREATED = "medication.orders.created";
    public static final String QUEUE_CHARGE_POSTED = "billing.charge.posted";
    public static final String QUEUE_LAB_RESULT_RELEASED = "lab.result.released";
    public static final String QUEUE_CLINICAL_CRITICAL_ALERT = "clinical.critical.alert";

    // Appointment
    public static final String APPOINTMENT_EXCHANGE = "zaqsa.appointment.exchange";
    public static final String QUEUE_APPOINTMENT_CONFIRMED = "zaqsa.appointment.confirmed.queue";
    public static final String RK_APPOINTMENT_CONFIRMED = "appointment.confirmed";

    // Billing
    public static final String BILLING_EXCHANGE = "zaqsa.billing.exchange";

    // EMR
    public static final String EMR_EVENTS_EXCHANGE = "zaqsa.emr.events";
    public static final String RK_MED_ADMIN_DUE = "medication.administration.due";

    // HR
    public static final String HR_EXCHANGE = "zaqsa.hr.exchange";

    // Inventory
    public static final String INVENTORY_EVENTS_EXCHANGE = "inventory.events";
    public static final String QUEUE_BED_RELEASED = "housekeeping.bed.released.queue";
    public static final String QUEUE_CSSD_RECALLED = "cssd.cycle.recalled.queue";
    public static final String QUEUE_BLOOD_ISSUED = "bloodbank.unit.issued.queue";
    public static final String RK_BED_RELEASED = "housekeeping.bed.released";
    public static final String RK_CSSD_RECALLED = "cssd.cycle.recalled";
    public static final String RK_BLOOD_ISSUED = "bloodbank.unit.issued";

    // IPD
    public static final String IPD_EXCHANGE = "ipd.exchange";
    public static final String QUEUE_IPD_BED_STATUS = "ipd.bed.status.queue";
    public static final String QUEUE_IPD_HOUSEKEEPING = "ipd.housekeeping.task.queue";
    public static final String RK_IPD_BED_STATUS = "ipd.bed.status";
    public static final String RK_IPD_HOUSEKEEPING = "ipd.housekeeping.task";

    // Patient
    public static final String PATIENT_EVENTS_EXCHANGE = "patient.events";
    public static final String QUEUE_PATIENT_REGISTERED = "patient.registered.queue";
    public static final String QUEUE_PATIENT_UPDATED = "patient.updated.queue";
    public static final String RK_PATIENT_REGISTERED = "patient.registered";
    public static final String RK_PATIENT_UPDATED = "patient.updated";

    // Radiology
    public static final String RADIOLOGY_EVENTS_EXCHANGE = "zaqsa.radiology.events";
    public static final String QUEUE_RADIOLOGY_REPORT_RELEASED = "radiology.report.released";
    public static final String RK_RADIOLOGY_REPORT_RELEASED = "radiology.report.released";

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitAdmin hospitalRabbitAdmin(
            ConnectionFactory connectionFactory,
            @Value("${hospital.rabbitmq.auto-declare:false}") boolean autoDeclare) {
        RabbitAdmin admin = new RabbitAdmin(connectionFactory);
        admin.setAutoStartup(autoDeclare);
        admin.setIgnoreDeclarationExceptions(true);
        return admin;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory,
            MessageConverter jackson2JsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jackson2JsonMessageConverter);
        return template;
    }

    @Bean
    public Declarables hospitalRabbitDeclarables() {
        TopicExchange zaqsaEventsExchange = ExchangeBuilder.topicExchange(ZAQSA_EVENTS_EXCHANGE).durable(true).build();
        TopicExchange appointmentExchange = ExchangeBuilder.topicExchange(APPOINTMENT_EXCHANGE).durable(true).build();
        TopicExchange billingExchange = ExchangeBuilder.topicExchange(BILLING_EXCHANGE).durable(true).build();
        TopicExchange emrEventsExchange = ExchangeBuilder.topicExchange(EMR_EVENTS_EXCHANGE).durable(true).build();
        TopicExchange hrExchange = ExchangeBuilder.topicExchange(HR_EXCHANGE).durable(true).build();
        TopicExchange inventoryEventsExchange = ExchangeBuilder.topicExchange(INVENTORY_EVENTS_EXCHANGE).durable(true).build();
        TopicExchange ipdExchange = ExchangeBuilder.topicExchange(IPD_EXCHANGE).durable(true).build();
        TopicExchange patientEventsExchange = ExchangeBuilder.topicExchange(PATIENT_EVENTS_EXCHANGE).durable(true).build();
        TopicExchange radiologyEventsExchange = ExchangeBuilder.topicExchange(RADIOLOGY_EVENTS_EXCHANGE).durable(true).build();

        Queue medicationOrdersCreatedQueue = QueueBuilder.durable(QUEUE_MEDICATION_ORDERS_CREATED).build();
        Queue chargePostedQueue = QueueBuilder.durable(QUEUE_CHARGE_POSTED).build();
        Queue labResultReleasedQueue = QueueBuilder.durable(QUEUE_LAB_RESULT_RELEASED).build();
        Queue criticalAlertQueue = QueueBuilder.durable(QUEUE_CLINICAL_CRITICAL_ALERT).build();
        Queue appointmentConfirmedQueue = QueueBuilder.durable(QUEUE_APPOINTMENT_CONFIRMED).build();
        Queue bedReleasedQueue = QueueBuilder.durable(QUEUE_BED_RELEASED).build();
        Queue cssdRecalledQueue = QueueBuilder.durable(QUEUE_CSSD_RECALLED).build();
        Queue bloodIssuedQueue = QueueBuilder.durable(QUEUE_BLOOD_ISSUED).build();
        Queue ipdBedStatusQueue = QueueBuilder.durable(QUEUE_IPD_BED_STATUS).build();
        Queue ipdHousekeepingQueue = QueueBuilder.durable(QUEUE_IPD_HOUSEKEEPING).build();
        Queue patientRegisteredQueue = QueueBuilder.durable(QUEUE_PATIENT_REGISTERED).build();
        Queue patientUpdatedQueue = QueueBuilder.durable(QUEUE_PATIENT_UPDATED).build();
        Queue radiologyReportReleasedQueue = QueueBuilder.durable(QUEUE_RADIOLOGY_REPORT_RELEASED).build();

        return new Declarables(
                zaqsaEventsExchange,
                appointmentExchange,
                billingExchange,
                emrEventsExchange,
                hrExchange,
                inventoryEventsExchange,
                ipdExchange,
                patientEventsExchange,
                radiologyEventsExchange,
                medicationOrdersCreatedQueue,
                chargePostedQueue,
                labResultReleasedQueue,
                criticalAlertQueue,
                appointmentConfirmedQueue,
                bedReleasedQueue,
                cssdRecalledQueue,
                bloodIssuedQueue,
                ipdBedStatusQueue,
                ipdHousekeepingQueue,
                patientRegisteredQueue,
                patientUpdatedQueue,
                radiologyReportReleasedQueue,
                BindingBuilder.bind(medicationOrdersCreatedQueue).to(zaqsaEventsExchange).with(RK_MEDICATION_ORDERS_CREATED),
                BindingBuilder.bind(chargePostedQueue).to(zaqsaEventsExchange).with(RK_CHARGE_POSTED),
                BindingBuilder.bind(labResultReleasedQueue).to(zaqsaEventsExchange).with(RK_LAB_RESULT_RELEASED),
                BindingBuilder.bind(criticalAlertQueue).to(zaqsaEventsExchange).with(RK_CLINICAL_CRITICAL_ALERT),
                BindingBuilder.bind(appointmentConfirmedQueue).to(appointmentExchange).with(RK_APPOINTMENT_CONFIRMED),
                BindingBuilder.bind(bedReleasedQueue).to(inventoryEventsExchange).with(RK_BED_RELEASED),
                BindingBuilder.bind(cssdRecalledQueue).to(inventoryEventsExchange).with(RK_CSSD_RECALLED),
                BindingBuilder.bind(bloodIssuedQueue).to(inventoryEventsExchange).with(RK_BLOOD_ISSUED),
                BindingBuilder.bind(ipdBedStatusQueue).to(ipdExchange).with(RK_IPD_BED_STATUS),
                BindingBuilder.bind(ipdHousekeepingQueue).to(ipdExchange).with(RK_IPD_HOUSEKEEPING),
                BindingBuilder.bind(patientRegisteredQueue).to(patientEventsExchange).with(RK_PATIENT_REGISTERED),
                BindingBuilder.bind(patientUpdatedQueue).to(patientEventsExchange).with(RK_PATIENT_UPDATED),
                BindingBuilder.bind(radiologyReportReleasedQueue).to(radiologyEventsExchange).with(RK_RADIOLOGY_REPORT_RELEASED)
        );
    }

    /**
     * Failsafe publisher helper: sends AMQP events when RabbitMQ is enabled/online,
     * and logs warnings instead of failing clinical transactions when RabbitMQ is absent.
     */
    @Slf4j
    @Component
    public static class SafeRabbitPublisher {

        private final ObjectProvider<RabbitTemplate> rabbitTemplateProvider;
        private final boolean enabled;

        public SafeRabbitPublisher(
                ObjectProvider<RabbitTemplate> rabbitTemplateProvider,
                @Value("${hospital.rabbitmq.enabled:false}") boolean enabled) {
            this.rabbitTemplateProvider = rabbitTemplateProvider;
            this.enabled = enabled;
        }

        public void publish(String exchange, String routingKey, Object payload) {
            if (!enabled) {
                log.debug("RabbitMQ disabled; skipped event exchange={} routingKey={}", exchange, routingKey);
                return;
            }
            RabbitTemplate template = rabbitTemplateProvider.getIfAvailable();
            if (template == null) {
                log.warn("RabbitTemplate unavailable; skipped event exchange={} routingKey={}", exchange, routingKey);
                return;
            }
            try {
                template.convertAndSend(exchange, routingKey, payload);
            } catch (AmqpException ex) {
                log.warn("RabbitMQ offline; event not delivered exchange={} routingKey={} err={}",
                        exchange, routingKey, ex.getMessage());
            }
        }
    }
}
