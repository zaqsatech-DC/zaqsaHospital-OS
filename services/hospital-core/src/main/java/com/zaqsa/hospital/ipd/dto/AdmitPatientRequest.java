package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.AdmissionType;
import jakarta.validation.constraints.NotNull;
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
public class AdmitPatientRequest {

    @NotNull(message = "Patient ID is required")
    private UUID patientId;

    private String patientUhid;
    private UUID encounterId;

    @NotNull(message = "Attending doctor ID is required")
    private UUID attendingDoctorId;

    @NotNull(message = "Bed ID is required")
    private UUID bedId;

    @NotNull(message = "Admission type is required")
    private AdmissionType admissionType;

    private String chiefComplaint;
    private String provisionalDiagnosis;
    private Instant expectedDischargeAt;
    private String admittedBy;
    private String notes;
}
