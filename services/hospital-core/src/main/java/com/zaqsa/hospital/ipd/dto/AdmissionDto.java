package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.AdmissionStatus;
import com.zaqsa.hospital.ipd.entity.AdmissionType;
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
public class AdmissionDto {
    private UUID id;
    private String admissionNumber;
    private UUID patientId;
    private String patientUhid;
    private UUID encounterId;
    private UUID attendingDoctorId;
    private UUID bedId;
    private String bedNumber;
    private UUID wardId;
    private String wardName;
    private AdmissionType admissionType;
    private AdmissionStatus status;
    private String chiefComplaint;
    private String provisionalDiagnosis;
    private Instant admittedAt;
    private Instant expectedDischargeAt;
    private Instant dischargedAt;
    private String dischargeSummary;
    private String dischargeDisposition;
}
