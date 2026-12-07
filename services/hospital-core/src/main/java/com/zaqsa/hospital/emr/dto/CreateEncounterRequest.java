package com.zaqsa.hospital.emr.dto;

import com.zaqsa.hospital.emr.entity.EncounterType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEncounterRequest {

    @NotBlank(message = "branchId is required")
    private String branchId;

    /**
     * Optional for EMERGENCY encounters opened without prior patient demographics.
     */
    private UUID patientId;

    private String temporaryPatientRef;

    private UUID appointmentId;

    @NotBlank(message = "departmentId is required")
    private String departmentId;

    @NotNull(message = "attendingDoctorId is required")
    private UUID attendingDoctorId;

    @NotNull(message = "encounterType is required")
    private EncounterType encounterType;

    private String chiefComplaint;

    private String triageLevel;
}
