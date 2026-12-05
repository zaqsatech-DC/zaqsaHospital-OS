package com.zaqsa.radiology.event;

import com.zaqsa.radiology.config.RabbitMQConfig;
import com.zaqsa.radiology.config.TenantFilter;
import com.zaqsa.radiology.entity.RadiologyOrder;
import com.zaqsa.radiology.entity.RadiologyReport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
@Slf4j
public class RadiologyEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishReportReleased(RadiologyOrder order, RadiologyReport report) {
        RadiologyReportReleasedEvent event = RadiologyReportReleasedEvent.builder()
            .eventType("RADIOLOGY_REPORT_RELEASED")
            .orderId(order.getId())
            .reportId(report.getId())
            .encounterId(order.getEncounterId())
            .patientId(order.getPatientId())
            .modality(order.getModality().name())
            .studyDescription(order.getStudyDescription())
            .accessionNumber(order.getAccessionNumber())
            .impression(report.getImpression())
            .version(report.getVersion())
            .reportUrl(report.getReportUrl())
            .signedBy(report.getSignedBy())
            .releasedAt(LocalDateTime.now())
            .tenantId(TenantFilter.getCurrentTenant())
            .build();

        rabbitTemplate.convertAndSend(
            RabbitMQConfig.RADIOLOGY_EVENTS_EXCHANGE,
            RabbitMQConfig.RK_RADIOLOGY_REPORT_RELEASED,
            event
        );
        log.info("Published radiology.report.released event: orderId={}, reportId={}, accession={}",
            order.getId(), report.getId(), order.getAccessionNumber());
    }
}
