package com.zaqsa.hospital.ipd.event;

import com.zaqsa.hospital.ipd.entity.Bed;
import com.zaqsa.hospital.ipd.entity.BedStatus;
import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class IpdEventPublisher {

    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Value("${ipd.rabbitmq.exchange:ipd.exchange}")
    private String exchange;

    @Value("${ipd.rabbitmq.routing-key.bed-status:ipd.bed.status}")
    private String bedStatusRoutingKey;

    @Value("${ipd.rabbitmq.routing-key.housekeeping:ipd.housekeeping.task}")
    private String housekeepingRoutingKey;

    public void publishBedStatusChanged(Bed bed, BedStatus previousStatus, BedStatus newStatus) {
        BedStatusEvent event = BedStatusEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .tenantId(bed.getTenantId())
                .branchId(bed.getBranchId())
                .bedId(bed.getId())
                .wardId(bed.getWard().getId())
                .bedNumber(bed.getBedNumber())
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .patientId(bed.getCurrentPatientId())
                .admissionId(bed.getCurrentAdmissionId())
                .occurredAt(Instant.now())
                .build();

        rabbitPublisher.publish(exchange, bedStatusRoutingKey, event);
        log.info("Queued ipd.bed.status event: bedId={}, {} -> {}", bed.getId(), previousStatus, newStatus);
    }

    public void publishHousekeepingTask(Bed bed, UUID admissionId, String taskType, String priority) {
        HousekeepingTaskEvent event = HousekeepingTaskEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .tenantId(bed.getTenantId())
                .branchId(bed.getBranchId())
                .bedId(bed.getId())
                .wardId(bed.getWard().getId())
                .wardCode(bed.getWard().getWardCode())
                .bedNumber(bed.getBedNumber())
                .roomNumber(bed.getRoomNumber())
                .taskType(taskType)
                .priority(priority)
                .triggeredByAdmissionId(admissionId)
                .requestedAt(Instant.now())
                .build();

        rabbitPublisher.publish(exchange, housekeepingRoutingKey, event);
        log.info("Queued housekeeping task event: bedId={}, ward={}, taskType={}",
                bed.getId(), bed.getWard().getWardCode(), taskType);
    }
}
