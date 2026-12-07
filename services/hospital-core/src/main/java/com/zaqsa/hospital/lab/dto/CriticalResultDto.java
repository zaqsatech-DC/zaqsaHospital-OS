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
public class CriticalResultDto {
    private Long resultId;
    private Long orderId;
    private Long patientId;
    private Long encounterId;
    private String testCode;
    private String testName;
    private String parameterName;
    private String resultValue;
    private String unit;
    private String normalRange;
    private Long orderedBy;
    private LocalDateTime enteredAt;
    private Boolean acknowledged;
    private Long criticalAcknowledgedBy;
    private LocalDateTime criticalAcknowledgedAt;
}
