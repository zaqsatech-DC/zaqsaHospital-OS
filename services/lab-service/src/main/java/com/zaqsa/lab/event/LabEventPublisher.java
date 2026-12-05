package com.zaqsa.lab.event;

import com.zaqsa.lab.entity.LabOrder;
import com.zaqsa.lab.entity.LabResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LabEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${zaqsa.lab.rabbitmq.exchange:zaqsa.events}")
    private String exchangeName;

    @Value("${zaqsa.lab.rabbitmq.result-released-queue:lab.result.released}")
    private String resultReleasedRoutingKey;

    @Value("${zaqsa.lab.rabbitmq.critical-alert-queue:clinical.critical.alert}")
    private String criticalAlertRoutingKey;

    public void publishResultReleased(LabOrder order, boolean isCritical) {
        LabResultReleasedEvent event = LabResultReleasedEvent.builder()
                .eventType("LAB_RESULT_RELEASED")
                .orderId(String.valueOf(order.getId()))
                .patientId(String.valueOf(order.getPatientId()))
                .testName(order.getTest().getName())
                .isCritical(isCritical)
                .tenantId(String.valueOf(order.getTenantId()))
                .build();

        try {
            rabbitTemplate.convertAndSend(exchangeName, resultReleasedRoutingKey, event);
            log.info("Published lab.result.released event for orderId={}, tenantId={}, isCritical={}",
                    order.getId(), order.getTenantId(), isCritical);
        } catch (AmqpException ex) {
            log.error("Failed to publish lab.result.released event for orderId={}: {}",
                    order.getId(), ex.getMessage(), ex);
        }
    }

    public void publishCriticalAlert(LabOrder order, LabResult result) {
        String message = String.format(
                "CRITICAL LAB RESULT: %s (%s) = %s %s (Normal: %s) for Patient #%d",
                order.getTest().getName(),
                result.getParameterName(),
                result.getResultValue(),
                result.getUnit() != null ? result.getUnit() : "",
                result.getNormalRange() != null ? result.getNormalRange() : "N/A",
                order.getPatientId()
        );

        CriticalAlertEvent event = CriticalAlertEvent.builder()
                .eventType("CLINICAL_CRITICAL_ALERT")
                .patientId(String.valueOf(order.getPatientId()))
                .encounterId(String.valueOf(order.getEncounterId()))
                .alertType("CRITICAL_LAB")
                .message(message.trim())
                .recipientDoctorId(String.valueOf(order.getOrderedBy()))
                .tenantId(String.valueOf(order.getTenantId()))
                .build();

        try {
            rabbitTemplate.convertAndSend(exchangeName, criticalAlertRoutingKey, event);
            log.warn("Published clinical.critical.alert event for orderId={}, resultId={}, parameter={}",
                    order.getId(), result.getId(), result.getParameterName());
        } catch (AmqpException ex) {
            log.error("Failed to publish clinical.critical.alert event for orderId={}, resultId={}: {}",
                    order.getId(), result.getId(), ex.getMessage(), ex);
        }
    }
}
