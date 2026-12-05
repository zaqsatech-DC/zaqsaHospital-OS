package com.zaqsa.emr.service;

import com.zaqsa.emr.config.TenantFilter;
import com.zaqsa.emr.dto.MedicationOrderDto;
import com.zaqsa.emr.entity.Encounter;
import com.zaqsa.emr.entity.MedStatus;
import com.zaqsa.emr.entity.MedicationOrder;
import com.zaqsa.emr.exception.ResourceNotFoundException;
import com.zaqsa.emr.repository.EncounterRepository;
import com.zaqsa.emr.repository.MedicationOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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

    @Transactional
    public MedicationOrderDto createOrder(MedicationOrderDto request) {
        String tenantId = TenantFilter.getCurrentTenant();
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
        return toDto(saved);
    }

    @Transactional
    public MedicationOrderDto holdOrder(UUID orderId, UUID heldBy, String reason) {
        String tenantId = TenantFilter.getCurrentTenant();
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
        String tenantId = TenantFilter.getCurrentTenant();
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
        String tenantId = TenantFilter.getCurrentTenant();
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
