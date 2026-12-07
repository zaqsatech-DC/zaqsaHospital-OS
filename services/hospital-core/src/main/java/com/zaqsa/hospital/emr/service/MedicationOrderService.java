package com.zaqsa.hospital.emr.service;

import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import com.zaqsa.hospital.shared.event.MedicationOrderCreatedEvent;
import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.emr.dto.MedicationOrderDto;
import com.zaqsa.hospital.emr.entity.Encounter;
import com.zaqsa.hospital.emr.entity.MedStatus;
import com.zaqsa.hospital.emr.entity.MedicationOrder;
import com.zaqsa.hospital.emr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.emr.repository.EncounterRepository;
import com.zaqsa.hospital.emr.repository.MedicationOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MedicationOrderService {

    private final MedicationOrderRepository orderRepository;
    private final EncounterRepository encounterRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Transactional
    public MedicationOrderDto createOrder(MedicationOrderDto request) {
        String tenantId = TenantContext.getCurrentTenant();
        Encounter encounter = encounterRepository.findByIdAndTenantId(request.getEncounterId(), tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Encounter not found: " + request.getEncounterId()));

        MedicationOrder order = MedicationOrder.builder()
            .tenantId(tenantId)
            .encounterId(request.getEncounterId())
            .patientId(request.getPatientId() != null ? request.getPatientId() : encounter.getPatientId())
            .drugName(request.getDrugName())
            .genericName(request.getGenericName())
            .rxnormCode(request.getRxNormCode())
            .dose(request.getDose())
            .doseUnit(request.getDoseUnit())
            .route(request.getRoute())
            .frequency(request.getFrequency())
            .durationDays(request.getDurationDays())
            .quantity(request.getQuantity())
            .instructions(request.getInstructions())
            .status(MedStatus.ACTIVE)
            .orderedBy(request.getOrderedBy())
            .orderedAt(Instant.now())
            .startDate(request.getStartDate() != null ? request.getStartDate() : Instant.now())
            .endDate(request.getEndDate())
            .build();

        MedicationOrder saved = orderRepository.save(order);
        log.info("Created medication order id={}, drug={}, encounterId={}, tenant={}",
            saved.getId(), saved.getDrugName(), saved.getEncounterId(), tenantId);
        publishMedicationOrderCreated(saved, tenantId);
        return toDto(saved);
    }

    private void publishMedicationOrderCreated(MedicationOrder saved, String tenantId) {
        Long numericTenantId = 1L;
        if (tenantId != null && !tenantId.isBlank()) {
            try {
                numericTenantId = Long.parseLong(tenantId.trim());
            } catch (NumberFormatException ignored) {
                // fallback 1L
            }
        }
        String doseFormatted = saved.getDose() != null
                ? saved.getDose().toPlainString() + (saved.getDoseUnit() != null ? " " + saved.getDoseUnit() : "")
                : saved.getDoseUnit();

        MedicationOrderCreatedEvent event = MedicationOrderCreatedEvent.builder()
                .eventType("MEDICATION_ORDER_CREATED")
                .tenantId(numericTenantId)
                .medicationOrderId(uuidToPositiveLong(saved.getId()))
                .patientId(uuidToPositiveLong(saved.getPatientId()))
                .encounterId(uuidToPositiveLong(saved.getEncounterId()))
                .drugCode(saved.getRxnormCode())
                .drugName(saved.getDrugName())
                .dose(doseFormatted)
                .frequency(saved.getFrequency())
                .quantity(saved.getQuantity() != null ? saved.getQuantity() : 1)
                .isStat(false)
                .isNarcotic(false)
                .orderedBy(uuidToPositiveLong(saved.getOrderedBy()))
                .build();

        applicationEventPublisher.publishEvent(event);
        rabbitPublisher.publish(
                RabbitMQConfig.ZAQSA_EVENTS_EXCHANGE,
                RabbitMQConfig.RK_MEDICATION_ORDERS_CREATED,
                event
        );
    }

    private Long uuidToPositiveLong(UUID uuid) {
        if (uuid == null) {
            return null;
        }
        // Keep within IEEE-754 53-bit safe integer range (<= 2^50 - 1) so JS/React clients do not round IDs.
        long bits = (uuid.getMostSignificantBits() ^ uuid.getLeastSignificantBits()) & 0x0003FFFFFFFFFFFFL;
        return bits == 0L ? 1L : bits;
    }

    @Transactional
    public MedicationOrderDto holdOrder(UUID orderId, UUID heldBy, String reason) {
        String tenantId = TenantContext.getCurrentTenant();
        MedicationOrder order = orderRepository.findByIdAndTenantId(orderId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Medication order not found: " + orderId));

        if (order.getStatus() != MedStatus.ACTIVE) {
            throw new IllegalStateException("Only ACTIVE medication orders can be placed on hold");
        }

        order.setStatus(MedStatus.ON_HOLD);
        order.setHeldBy(heldBy);
        order.setHeldAt(Instant.now());
        order.setHoldReason(reason);

        MedicationOrder saved = orderRepository.save(order);
        log.info("Held medication order id={}, heldBy={}, tenant={}", orderId, heldBy, tenantId);
        return toDto(saved);
    }

    @Transactional
    public MedicationOrderDto discontinueOrder(UUID orderId, UUID discontinuedBy, String reason) {
        String tenantId = TenantContext.getCurrentTenant();
        MedicationOrder order = orderRepository.findByIdAndTenantId(orderId, tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Medication order not found: " + orderId));

        if (order.getStatus() == MedStatus.DISCONTINUED || order.getStatus() == MedStatus.CANCELLED) {
            throw new IllegalStateException("Medication order is already " + order.getStatus());
        }

        order.setStatus(MedStatus.DISCONTINUED);
        order.setDiscontinuedBy(discontinuedBy);
        order.setDiscontinuedAt(Instant.now());
        order.setDiscontinueReason(reason);

        MedicationOrder saved = orderRepository.save(order);
        log.info("Discontinued medication order id={}, by={}, tenant={}", orderId, discontinuedBy, tenantId);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<MedicationOrderDto> getByEncounter(UUID encounterId) {
        String tenantId = TenantContext.getCurrentTenant();
        return orderRepository.findByEncounterIdAndTenantIdOrderByOrderedAtDesc(encounterId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    private MedicationOrderDto toDto(MedicationOrder o) {
        return MedicationOrderDto.builder()
            .id(o.getId())
            .tenantId(o.getTenantId())
            .encounterId(o.getEncounterId())
            .patientId(o.getPatientId())
            .drugName(o.getDrugName())
            .genericName(o.getGenericName())
            .rxNormCode(o.getRxnormCode())
            .dose(o.getDose())
            .doseUnit(o.getDoseUnit())
            .route(o.getRoute())
            .frequency(o.getFrequency())
            .durationDays(o.getDurationDays())
            .quantity(o.getQuantity())
            .instructions(o.getInstructions())
            .status(o.getStatus())
            .orderedBy(o.getOrderedBy())
            .orderedAt(o.getOrderedAt())
            .startDate(o.getStartDate())
            .endDate(o.getEndDate())
            .heldBy(o.getHeldBy())
            .heldAt(o.getHeldAt())
            .holdReason(o.getHoldReason())
            .discontinuedBy(o.getDiscontinuedBy())
            .discontinuedAt(o.getDiscontinuedAt())
            .discontinueReason(o.getDiscontinueReason())
            .createdAt(o.getCreatedAt())
            .updatedAt(o.getUpdatedAt())
            .build();
    }
}
