package com.zaqsa.hospital.ipd.event;

import com.zaqsa.hospital.ipd.entity.BedStatus;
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
public class BedStatusEvent {
    private String eventId;
    private String tenantId;
    private String branchId;
    private UUID bedId;
    private UUID wardId;
    private String bedNumber;
    private BedStatus previousStatus;
    private BedStatus newStatus;
    private UUID patientId;
    private UUID admissionId;
    private Instant occurredAt;
}
