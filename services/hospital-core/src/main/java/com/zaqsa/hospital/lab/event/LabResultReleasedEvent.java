package com.zaqsa.hospital.lab.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LabResultReleasedEvent {
    private String eventType;
    private String orderId;
    private String patientId;
    private String patientName;
    private String patientEmail;
    private String patientPhone;
    private String testName;
    private boolean isCritical;
    private String tenantId;
}
