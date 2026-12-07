package com.zaqsa.hospital.hr.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "staff_biometrics", uniqueConstraints = {
        @UniqueConstraint(name = "uq_bio_tenant_token", columnNames = {"tenant_id", "biometric_token"}),
        @UniqueConstraint(name = "uq_bio_staff_finger", columnNames = {"staff_id", "finger_index"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffBiometric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "staff_id", nullable = false)
    private Long staffId;

    @Enumerated(EnumType.STRING)
    @Column(name = "finger_index", nullable = false, length = 20)
    @Builder.Default
    private BiometricFinger fingerIndex = BiometricFinger.RIGHT_INDEX;

    @Column(name = "biometric_token", nullable = false, length = 128)
    private String biometricToken;

    @Column(name = "template_hash", nullable = false, length = 255)
    private String templateHash;

    @Column(name = "device_id", length = 64)
    @Builder.Default
    private String deviceId = "KIOSK-MAIN-01";

    @Column(name = "enrolled_by")
    private Long enrolledBy;

    @Column(name = "enrolled_at", nullable = false)
    private Instant enrolledAt;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @PrePersist
    void prePersist() {
        if (fingerIndex == null) {
            fingerIndex = BiometricFinger.RIGHT_INDEX;
        }
        if (enrolledAt == null) {
            enrolledAt = Instant.now();
        }
        if (isActive == null) {
            isActive = true;
        }
        if (deviceId == null || deviceId.isBlank()) {
            deviceId = "KIOSK-MAIN-01";
        }
    }
}
