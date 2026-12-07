package com.zaqsa.hospital.emr.dto;

import com.zaqsa.hospital.emr.entity.EncounterStatus;
import com.zaqsa.hospital.emr.entity.EncounterType;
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
public class EncounterDto {
    private UUID id;
    private String tenantId;
    private String branchId;
    private UUID patientId;
    private String temporaryPatientRef;
    private UUID appointmentId;
    private String departmentId;
    private UUID attendingDoctorId;
    private EncounterType encounterType;
    private EncounterStatus status;
    private String chiefComplaint;
    private String triageLevel;
    private Instant openedAt;
    private Instant closedAt;
    private UUID closedBy;
    private String cancellationReason;
    private Instant createdAt;
    private Instant updatedAt;
}
