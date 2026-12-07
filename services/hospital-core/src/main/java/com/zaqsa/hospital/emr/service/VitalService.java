package com.zaqsa.hospital.emr.service;

import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.emr.dto.VitalDto;
import com.zaqsa.hospital.emr.entity.Encounter;
import com.zaqsa.hospital.emr.entity.Vital;
import com.zaqsa.hospital.emr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.emr.repository.EncounterRepository;
import com.zaqsa.hospital.emr.repository.VitalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class VitalService {

    private final VitalRepository vitalRepository;
    private final EncounterRepository encounterRepository;
    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Transactional
    public VitalDto recordVitals(VitalDto request) {
        String tenantId = TenantContext.getCurrentTenant();
        Encounter encounter = encounterRepository.findByIdAndTenantId(request.getEncounterId(), tenantId)
            .orElseThrow(() -> new ResourceNotFoundException("Encounter not found: " + request.getEncounterId()));

        List<String> flags = evaluateCriticalFlags(request);
        boolean isCritical = !flags.isEmpty();

        Vital vital = Vital.builder()
            .tenantId(tenantId)
            .encounterId(request.getEncounterId())
            .patientId(request.getPatientId() != null ? request.getPatientId() : encounter.getPatientId())
            .recordedBy(request.getRecordedBy())
            .recordedAt(request.getRecordedAt() != null ? request.getRecordedAt() : Instant.now())
            .temperatureC(request.getTemperatureC())
            .heartRateBpm(request.getHeartRateBpm())
            .systolicBp(request.getSystolicBp())
            .diastolicBp(request.getDiastolicBp())
            .respiratoryRate(request.getRespiratoryRate())
            .spo2Percent(request.getSpo2Percent())
            .bloodGlucoseMgDl(request.getBloodGlucoseMgDl())
            .weightKg(request.getWeightKg())
            .heightCm(request.getHeightCm())
            .painScore(request.getPainScore())
            .isCritical(isCritical)
            .criticalFlags(isCritical ? String.join(",", flags) : null)
            .notes(request.getNotes())
            .build();

        Vital saved = vitalRepository.save(vital);

        if (isCritical) {
            publishCriticalAlert(saved, flags);
        }

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<VitalDto> getByEncounter(UUID encounterId) {
        String tenantId = TenantContext.getCurrentTenant();
        return vitalRepository.findByEncounterIdAndTenantIdOrderByRecordedAtDesc(encounterId, tenantId)
            .stream()
            .map(this::toDto)
            .toList();
    }

    private List<String> evaluateCriticalFlags(VitalDto v) {
        List<String> flags = new ArrayList<>();
        if (v.getSpo2Percent() != null && v.getSpo2Percent() < 90) {
            flags.add("LOW_SPO2:" + v.getSpo2Percent());
        }
        if (v.getHeartRateBpm() != null && (v.getHeartRateBpm() < 40 || v.getHeartRateBpm() > 140)) {
            flags.add("CRITICAL_HR:" + v.getHeartRateBpm());
        }
        if (v.getSystolicBp() != null && (v.getSystolicBp() < 80 || v.getSystolicBp() > 180)) {
            flags.add("CRITICAL_SBP:" + v.getSystolicBp());
        }
        if (v.getTemperatureC() != null && (v.getTemperatureC().compareTo(new BigDecimal("35.0")) < 0
                || v.getTemperatureC().compareTo(new BigDecimal("39.5")) > 0)) {
            flags.add("CRITICAL_TEMP:" + v.getTemperatureC());
        }
        if (v.getRespiratoryRate() != null && (v.getRespiratoryRate() < 8 || v.getRespiratoryRate() > 30)) {
            flags.add("CRITICAL_RR:" + v.getRespiratoryRate());
        }
        if (v.getBloodGlucoseMgDl() != null && (v.getBloodGlucoseMgDl().compareTo(new BigDecimal("50")) < 0
                || v.getBloodGlucoseMgDl().compareTo(new BigDecimal("400")) > 0)) {
            flags.add("CRITICAL_GLUCOSE:" + v.getBloodGlucoseMgDl());
        }
        return flags;
    }

    private void publishCriticalAlert(Vital vital, List<String> flags) {
        Map<String, Object> event = Map.of(
            "eventType", "clinical.critical.alert",
            "tenantId", vital.getTenantId(),
            "encounterId", vital.getEncounterId().toString(),
            "patientId", vital.getPatientId() != null ? vital.getPatientId().toString() : "UNKNOWN",
            "vitalId", vital.getId().toString(),
            "flags", flags,
            "recordedAt", vital.getRecordedAt().toString()
        );
        rabbitPublisher.publish(
            RabbitMQConfig.EMR_EVENTS_EXCHANGE,
            RabbitMQConfig.RK_CLINICAL_CRITICAL_ALERT,
            event
        );
        log.warn("Published clinical.critical.alert for encounterId={}, flags={}", vital.getEncounterId(), flags);
    }

    private VitalDto toDto(Vital v) {
        return VitalDto.builder()
            .id(v.getId())
            .tenantId(v.getTenantId())
            .encounterId(v.getEncounterId())
            .patientId(v.getPatientId())
            .recordedBy(v.getRecordedBy())
            .recordedAt(v.getRecordedAt())
            .temperatureC(v.getTemperatureC())
            .heartRateBpm(v.getHeartRateBpm())
            .systolicBp(v.getSystolicBp())
            .diastolicBp(v.getDiastolicBp())
            .respiratoryRate(v.getRespiratoryRate())
            .spo2Percent(v.getSpo2Percent())
            .bloodGlucoseMgDl(v.getBloodGlucoseMgDl())
            .weightKg(v.getWeightKg())
            .heightCm(v.getHeightCm())
            .painScore(v.getPainScore())
            .isCritical(v.getIsCritical())
            .criticalFlags(v.getCriticalFlags())
            .notes(v.getNotes())
            .createdAt(v.getCreatedAt())
            .build();
    }
}
