package com.zaqsa.hospital.lab.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabResultDto {
    private Long id;
    private Long orderId;
    private Long tenantId;
    private String parameterName;
    private String resultValue;
    private String unit;
    private String normalRange;
    private Boolean isAbnormal;
    private Boolean isCritical;
    private Long criticalAcknowledgedBy;
    private LocalDateTime criticalAcknowledgedAt;
    private Long enteredBy;
    private LocalDateTime enteredAt;
    private Long verifiedBy;
    private LocalDateTime verifiedAt;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private Long releasedBy;
    private LocalDateTime releasedAt;
    private String reportUrl;
    private Integer version;
    private Boolean isLatest;
    private Long parentResultId;
    private String amendmentReason;
}
