package com.zaqsa.hospital.emr.service;

import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.emr.dto.AdministrationDto;
import com.zaqsa.hospital.emr.entity.MedStatus;
import com.zaqsa.hospital.emr.entity.MedicationAdministration;
import com.zaqsa.hospital.emr.entity.MedicationOrder;
import com.zaqsa.hospital.emr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.emr.repository.MedicationAdministrationRepository;
import com.zaqsa.hospital.emr.repository.MedicationOrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class MedicationAdministrationService {

    private final MedicationAdministrationRepository adminRepository;
    private final MedicationOrderRepository orderRepository;
    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Transactional
    public AdministrationDto recordAdministration(AdministrationDto request) {
        String tenantId = TenantContext.getCurrentTenant();
        MedicationOrder order = orderRepository.findByIdAndTenantId(request.getMedicationOrderId(), tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Medication order not found: " + request.getMedicationOrderId()));

        if (order.getStatus() != MedStatus.ACTIVE) {
            throw new IllegalStateException("Cannot administer medication for order in status: " + order.getStatus());
        }

        String status = request.getStatus() != null ? request.getStatus().toUpperCase() : "ADMINISTERED";
        boolean isMissed = "MISSED".equals(status);

        MedicationAdministration admin = MedicationAdministration.builder()
            .tenantId(tenantId)
            .encounterId(request.getEncounterId())
            .medicationOrderId(request.getMedicationOrderId())
            .scheduledAt(request.getScheduledAt())
            .administeredAt("ADMINISTERED".equals(status)
                ? (request.getAdministeredAt() != null ? request.getAdministeredAt() : Instant.now())
                : null)
            .administeredBy(request.getAdministeredBy())
            .doseGiven(request.getDoseGiven() != null ? request.getDoseGiven() : order.getDose())
            .doseUnit(request.getDoseUnit() != null ? request.getDoseUnit() : order.getDoseUnit())
            .status(status)
            .escalated(isMissed)
            .escalatedAt(isMissed ? Instant.now() : null)
            .notes(request.getNotes())
            .build();

        MedicationAdministration saved = adminRepository.save(admin);

        if (isMissed) {
            publishMedicationDueEvent(saved, order);
        }

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<AdministrationDto> getByOrder(UUID medicationOrderId) {
        String tenantId = TenantContext.getCurrentTenant();
        return adminRepository.findByMedicationOrderIdAndTenantIdOrderByScheduledAtAsc(medicationOrderId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    /**
     * Periodically checks for overdue SCHEDULED doses (>30 minutes past scheduledAt)
     * and escalates them as MISSED via RabbitMQ `medication.administration.due`.
     */
    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void escalateMissedDoses() {
        Instant cutoff = Instant.now().minus(30, ChronoUnit.MINUTES);
        List<MedicationAdministration> overdue = adminRepository
            .findByStatusAndEscalatedFalseAndScheduledAtBefore("SCHEDULED", cutoff);

        for (MedicationAdministration admin : overdue) {
            admin.setStatus("MISSED");
            admin.setEscalated(true);
            admin.setEscalatedAt(Instant.now());
            adminRepository.save(admin);

            orderRepository.findByIdAndTenantId(admin.getMedicationOrderId(), admin.getTenantId())
                .ifPresent(order -> publishMedicationDueEvent(admin, order));
        }
    }

    private void publishMedicationDueEvent(MedicationAdministration admin, MedicationOrder order) {
        Map<String, Object> event = Map.of(
            "eventType", "medication.administration.due",
            "tenantId", admin.getTenantId(),
            "administrationId", admin.getId().toString(),
            "medicationOrderId", order.getId().toString(),
            "encounterId", admin.getEncounterId().toString(),
            "drugName", order.getDrugName(),
            "dose", order.getDose().toString() + " " + order.getDoseUnit(),
            "scheduledAt", admin.getScheduledAt().toString(),
            "status", admin.getStatus()
        );
        rabbitPublisher.publish(
            RabbitMQConfig.EMR_EVENTS_EXCHANGE,
            RabbitMQConfig.RK_MED_ADMIN_DUE,
            event
        );
        log.warn("Published medication.administration.due event for orderId={}, adminId={}", order.getId(), admin.getId());
    }

    private AdministrationDto toDto(MedicationAdministration a) {
        return AdministrationDto.builder()
            .id(a.getId())
            .tenantId(a.getTenantId())
            .encounterId(a.getEncounterId())
            .medicationOrderId(a.getMedicationOrderId())
            .scheduledAt(a.getScheduledAt())
            .administeredAt(a.getAdministeredAt())
            .administeredBy(a.getAdministeredBy())
            .doseGiven(a.getDoseGiven())
            .doseUnit(a.getDoseUnit())
            .status(a.getStatus())
            .escalated(a.getEscalated())
            .escalatedAt(a.getEscalatedAt())
            .notes(a.getNotes())
            .createdAt(a.getCreatedAt())
            .build();
    }
}
