package com.zaqsa.hospital.pharmacy.event;

import com.zaqsa.hospital.pharmacy.entity.DispenseQueueItem;
import com.zaqsa.hospital.pharmacy.entity.DispenseQueueStatus;
import com.zaqsa.hospital.pharmacy.entity.DrugMaster;
import com.zaqsa.hospital.pharmacy.repository.DispenseQueueRepository;
import com.zaqsa.hospital.pharmacy.repository.DrugMasterRepository;
import com.zaqsa.hospital.shared.event.MedicationOrderCreatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consumes medication.orders.created events both from in-process EMR Spring application events
 * and external RabbitMQ messages, deduplicated idempotently by medicationOrderId.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MedicationOrderListener {

    private final DispenseQueueRepository dispenseQueueRepository;
    private final DrugMasterRepository drugMasterRepository;

    @EventListener
    @Transactional
    public void onInProcessMedicationOrderCreated(MedicationOrderCreatedEvent event) {
        processMedicationOrderCreated(event);
    }

    @RabbitListener(queues = "${pharmacy.rabbitmq.queues.medication-orders-created:medication.orders.created}")
    @Transactional
    public void onMedicationOrderCreated(MedicationOrderCreatedEvent event) {
        processMedicationOrderCreated(event);
    }

    private void processMedicationOrderCreated(MedicationOrderCreatedEvent event) {
        if (event == null || event.getMedicationOrderId() == null) {
            log.warn("Received invalid medication.orders.created event: {}", event);
            return;
        }

        if (dispenseQueueRepository.existsByMedicationOrderId(event.getMedicationOrderId())) {
            log.info("Medication order {} already in dispense queue, skipping duplicate event",
                    event.getMedicationOrderId());
            return;
        }

        Long tenantId = event.getTenantId() != null ? event.getTenantId() : 1L;
        Long drugId = event.getDrugId();
        boolean isNarcotic = Boolean.TRUE.equals(event.getIsNarcotic());

        if (drugId == null && event.getDrugCode() != null) {
            DrugMaster drug = drugMasterRepository.findByDrugCodeAndTenantId(event.getDrugCode(), tenantId)
                    .orElse(null);
            if (drug != null) {
                drugId = drug.getId();
                isNarcotic = isNarcotic || Boolean.TRUE.equals(drug.getIsNarcotic());
            }
        }

        DispenseQueueItem queueItem = DispenseQueueItem.builder()
                .tenantId(tenantId)
                .medicationOrderId(event.getMedicationOrderId())
                .patientId(event.getPatientId())
                .encounterId(event.getEncounterId())
                .drugId(drugId)
                .drugCode(event.getDrugCode())
                .drugName(event.getDrugName() != null ? event.getDrugName() : "Unknown Drug")
                .dose(event.getDose())
                .frequency(event.getFrequency())
                .requestedQuantity(event.getQuantity() != null ? event.getQuantity() : 1)
                .isStat(Boolean.TRUE.equals(event.getIsStat()))
                .isNarcotic(isNarcotic)
                .orderedBy(event.getOrderedBy())
                .status(DispenseQueueStatus.PENDING)
                .build();

        dispenseQueueRepository.save(queueItem);
        log.info("Queued medication order {} for patient {} (STAT={}, narcotic={})",
                event.getMedicationOrderId(), event.getPatientId(), queueItem.getIsStat(), queueItem.getIsNarcotic());
    }
}
