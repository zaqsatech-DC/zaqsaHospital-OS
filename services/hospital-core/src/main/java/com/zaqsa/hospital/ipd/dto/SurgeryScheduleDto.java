package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.AnesthesiaType;
import com.zaqsa.hospital.ipd.entity.SurgeryStatus;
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
public class SurgeryScheduleDto {
    private UUID id;
    private UUID theatreId;
    private String theatreCode;
    private String theatreName;
    private UUID admissionId;
    private UUID patientId;
    private UUID leadSurgeonId;
    private UUID anesthesiologistId;
    private String procedureName;
    private String procedureCode;
    private AnesthesiaType anesthesiaType;
    private SurgeryStatus status;
    private Instant scheduledStart;
    private Instant scheduledEnd;
    private Instant actualStart;
    private Instant actualEnd;
    private Boolean signInCompleted;
    private Boolean timeOutCompleted;
    private Boolean signOutCompleted;
    private Boolean checklistCompleted;
    private String checklistVerifiedBy;
    private Instant checklistVerifiedAt;
    private String preOpNotes;
    private String postOpNotes;
}
