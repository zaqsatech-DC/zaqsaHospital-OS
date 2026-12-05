package com.zaqsa.lab.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CriticalAlertEvent {
    private String eventType;
    private String patientId;
    private String encounterId;
    private String alertType;
    private String message;
    private String recipientDoctorId;
    private String tenantId;
}
