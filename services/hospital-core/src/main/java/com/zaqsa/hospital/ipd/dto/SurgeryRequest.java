package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.AnesthesiaType;
import jakarta.validation.constraints.NotBlank;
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
public class SurgeryRequest {

    @NotNull(message = "Theatre ID is required")
    private UUID theatreId;

    private UUID admissionId;

    @NotNull(message = "Patient ID is required")
    private UUID patientId;

    @NotNull(message = "Lead surgeon ID is required")
    private UUID leadSurgeonId;

    private UUID anesthesiologistId;

    @NotBlank(message = "Procedure name is required")
    private String procedureName;

    private String procedureCode;

    @NotNull(message = "Anesthesia type is required")
    private AnesthesiaType anesthesiaType;

    @NotNull(message = "Scheduled start time is required")
    private Instant scheduledStart;

    @NotNull(message = "Scheduled end time is required")
    private Instant scheduledEnd;

    private String preOpNotes;
}
