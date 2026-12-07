package com.zaqsa.hospital.patient.dto;

import com.zaqsa.hospital.patient.entity.PatientDocument;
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
public class PatientDocumentDto {
    private UUID id;
    private UUID patientId;
    private PatientDocument.DocumentType documentType;
    private String title;
    private String fileName;
    private String contentType;
    private long fileSize;
    private String uploadedBy;
    private String notes;
    private boolean active;
    private Instant createdAt;
}
