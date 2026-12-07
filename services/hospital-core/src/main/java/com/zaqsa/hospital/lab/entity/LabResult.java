package com.zaqsa.hospital.lab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "lab_results",
    indexes = {
        @Index(name = "idx_result_order", columnList = "order_id"),
        @Index(name = "idx_result_tenant", columnList = "tenant_id"),
        @Index(name = "idx_result_critical", columnList = "is_critical, critical_acknowledged_at")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private LabOrder order;

    @Column(name = "parameter_name", nullable = false, length = 255)
    private String parameterName;

    @Column(name = "result_value", length = 255)
    private String resultValue;

    @Column(length = 50)
    private String unit;

    @Column(name = "normal_range", length = 255)
    private String normalRange;

    @Builder.Default
    @Column(name = "is_abnormal", nullable = false)
    private Boolean isAbnormal = false;

    @Builder.Default
    @Column(name = "is_critical", nullable = false)
    private Boolean isCritical = false;

    @Column(name = "critical_acknowledged_by")
    private Long criticalAcknowledgedBy;

    @Column(name = "critical_acknowledged_at")
    private LocalDateTime criticalAcknowledgedAt;

    @Column(name = "entered_by")
    private Long enteredBy;

    @CreationTimestamp
    @Column(name = "entered_at", nullable = false, updatable = false)
    private LocalDateTime enteredAt;

    @Column(name = "verified_by")
    private Long verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "released_by")
    private Long releasedBy;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "report_url", length = 500)
    private String reportUrl;

    @Builder.Default
    @Column(nullable = false)
    private Integer version = 1;

    @Builder.Default
    @Column(name = "is_latest", nullable = false)
    private Boolean isLatest = true;

    @Column(name = "parent_result_id")
    private Long parentResultId;

    @Column(name = "amendment_reason", length = 500)
    private String amendmentReason;
}
