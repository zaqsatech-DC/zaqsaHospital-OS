package com.zaqsa.hospital.emr.dto;

import com.zaqsa.hospital.emr.entity.NoteType;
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
public class ClinicalNoteDto {
    private UUID id;
    private String tenantId;

    @NotNull(message = "encounterId is required")
    private UUID encounterId;

    private UUID noteGroupId;
    private Integer version;
    private Boolean isCurrent;

    @NotNull(message = "noteType is required")
    private NoteType noteType;

    private String subjective;
    private String objective;
    private String assessment;
    private String plan;
    private String content;

    @NotNull(message = "authorId is required")
    private UUID authorId;

    private Boolean isSigned;
    private UUID signedBy;
    private Instant signedAt;
    private String signatureHash;
    private String documentObjectKey;
    private UUID amendedFromNoteId;
    private String amendmentReason;
    private Instant createdAt;
}
