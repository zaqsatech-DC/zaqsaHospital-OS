package com.zaqsa.hospital.hr.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "attendance_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AttendanceLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "staff_id", nullable = false)
    private Long staffId;

    @Column(name = "biometric_id")
    private Long biometricId;

    @Column(name = "employee_code", nullable = false, length = 50)
    private String employeeCode;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "punch_type", nullable = false, length = 20)
    private PunchType punchType;

    @Column(name = "punched_at", nullable = false)
    private Instant punchedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_method", nullable = false, length = 30)
    @Builder.Default
    private VerificationMethod verificationMethod = VerificationMethod.FINGERPRINT_SCANNER;

    @Column(name = "finger_index", length = 30)
    private String fingerIndex;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Column(name = "match_score", precision = 5, scale = 2)
    private BigDecimal matchScore;

    @Column(name = "remarks", length = 255)
    private String remarks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (uuid == null || uuid.isBlank()) {
            uuid = UUID.randomUUID().toString();
        }
        Instant now = Instant.now();
        if (punchedAt == null) {
            punchedAt = now;
        }
        if (createdAt == null) {
            createdAt = now;
        }
        if (verificationMethod == null) {
            verificationMethod = VerificationMethod.FINGERPRINT_SCANNER;
        }
    }
}
