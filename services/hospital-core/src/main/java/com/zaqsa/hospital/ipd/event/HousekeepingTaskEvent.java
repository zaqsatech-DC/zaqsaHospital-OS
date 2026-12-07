package com.zaqsa.hospital.ipd.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HousekeepingTaskEvent {
    private String eventId;
    private String tenantId;
    private String branchId;
    private UUID bedId;
    private UUID wardId;
    private String wardCode;
    private String bedNumber;
    private String roomNumber;
    private String taskType; // e.g., TERMINAL_CLEANING, ROUTINE_SANITIZATION
    private String priority; // HIGH, NORMAL
    private UUID triggeredByAdmissionId;
    private Instant requestedAt;
}
