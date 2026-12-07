package com.zaqsa.hospital.patient.event;

import com.zaqsa.hospital.patient.entity.Patient;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PatientRegisteredEvent {

    private UUID eventId;
    private String eventType;
    private String tenantId;
    private String branchId;
    private UUID patientId;
    private String uhid;
    private String firstName;
    private String lastName;
    private LocalDate dateOfBirth;
    private Patient.Gender gender;
    private String phone;
    private String email;
    private String abhaNumber;
    private Instant occurredAt;
}
