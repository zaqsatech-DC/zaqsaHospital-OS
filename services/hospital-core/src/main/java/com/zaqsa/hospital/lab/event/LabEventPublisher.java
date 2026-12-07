package com.zaqsa.hospital.lab.event;

import com.zaqsa.hospital.lab.entity.LabOrder;
import com.zaqsa.hospital.lab.entity.LabResult;
import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class LabEventPublisher {

    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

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

        rabbitPublisher.publish(exchangeName, resultReleasedRoutingKey, event);
        log.info("Queued lab.result.released event for orderId={}, tenantId={}, isCritical={}",
                order.getId(), order.getTenantId(), isCritical);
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

        rabbitPublisher.publish(exchangeName, criticalAlertRoutingKey, event);
        log.warn("Queued clinical.critical.alert event for orderId={}, resultId={}, parameter={}",
                order.getId(), result.getId(), result.getParameterName());
    }
}
