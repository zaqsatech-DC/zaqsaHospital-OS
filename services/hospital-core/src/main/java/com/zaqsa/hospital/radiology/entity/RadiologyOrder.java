package com.zaqsa.hospital.radiology.entity;

import com.zaqsa.hospital.shared.security.TenantContext;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "radiology_orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RadiologyOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    @Column(name = "encounter_id", nullable = false)
    private Long encounterId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "modality", nullable = false, columnDefinition = "ENUM('X_RAY','CT','MRI','USG','MAMMOGRAPHY','PET','FLUOROSCOPY','DEXA','ECHO','ECG','EEG')")
    private Modality modality;

    @Column(name = "study_description", nullable = false, length = 500)
    private String studyDescription;

    @Column(name = "indication", columnDefinition = "TEXT")
    private String indication;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, columnDefinition = "ENUM('ROUTINE','URGENT','STAT')")
    @Builder.Default
    private RadiologyPriority priority = RadiologyPriority.ROUTINE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "ENUM('ORDERED','SCHEDULED','SAFETY_CHECKED','ACQUIRED','REPORTED','SIGNED','RELEASED','CANCELLED')")
    @Builder.Default
    private RadiologyOrderStatus status = RadiologyOrderStatus.ORDERED;

    @Column(name = "accession_number", length = 50)
    private String accessionNumber;

    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name = "acquired_at")
    private LocalDateTime acquiredAt;

    @Column(name = "ordered_by", nullable = false)
    private Long orderedBy;

    @Column(name = "ordered_at", nullable = false)
    private LocalDateTime orderedAt;

    @Column(name = "radiologist_id")
    private Long radiologistId;

    @Column(name = "contraindications", columnDefinition = "TEXT")
    private String contraindications;

    @Column(name = "tenant_id")
    private Long tenantId;

    @PrePersist
    protected void onCreate() {
        if (uuid == null || uuid.isBlank()) {
            uuid = UUID.randomUUID().toString();
        }
        if (tenantId == null && TenantContext.getCurrentTenant() != null) {
            try {
                tenantId = Long.parseLong(TenantContext.getCurrentTenant().trim());
            } catch (NumberFormatException ignored) {
                // fallback if non-numeric
            }
        }
        if (orderedAt == null) {
            orderedAt = LocalDateTime.now();
        }
        if (priority == null) {
            priority = RadiologyPriority.ROUTINE;
        }
        if (status == null) {
            status = RadiologyOrderStatus.ORDERED;
        }
    }
}
