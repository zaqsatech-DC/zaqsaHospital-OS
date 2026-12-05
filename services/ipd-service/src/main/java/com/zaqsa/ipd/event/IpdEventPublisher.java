package com.zaqsa.ipd.event;

import com.zaqsa.ipd.entity.Bed;
import com.zaqsa.ipd.entity.BedStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class IpdEventPublisher {

    private final RabbitTemplate rabbitTemplate;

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

        try {
            rabbitTemplate.convertAndSend(exchange, bedStatusRoutingKey, event);
            log.info("Published ipd.bed.status event: bedId={}, {} -> {}", bed.getId(), previousStatus, newStatus);
        } catch (Exception ex) {
            log.error("Failed to publish ipd.bed.status event for bedId={}", bed.getId(), ex);
        }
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

        try {
            rabbitTemplate.convertAndSend(exchange, housekeepingRoutingKey, event);
            log.info("Published housekeeping task event: bedId={}, ward={}, taskType={}",
                    bed.getId(), bed.getWard().getWardCode(), taskType);
        } catch (Exception ex) {
            log.error("Failed to publish housekeeping task event for bedId={}", bed.getId(), ex);
        }
    }
}
