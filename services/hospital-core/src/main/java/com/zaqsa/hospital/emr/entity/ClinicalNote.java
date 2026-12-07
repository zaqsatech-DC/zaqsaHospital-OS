package com.zaqsa.hospital.emr.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "clinical_notes",
    indexes = {
        @Index(name = "idx_notes_tenant_encounter", columnList = "tenant_id, encounter_id"),
        @Index(name = "idx_notes_group_current", columnList = "tenant_id, note_group_id, is_current")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClinicalNote {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "encounter_id", nullable = false)
    private UUID encounterId;

    @Column(name = "note_group_id", nullable = false)
    private UUID noteGroupId;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "is_current", nullable = false)
    private Boolean isCurrent;

    @Enumerated(EnumType.STRING)
    @Column(name = "note_type", nullable = false, length = 32)
    private NoteType noteType;

    @Column(name = "subjective", columnDefinition = "TEXT")
    private String subjective;

    @Column(name = "objective", columnDefinition = "TEXT")
    private String objective;

    @Column(name = "assessment", columnDefinition = "TEXT")
    private String assessment;

    @Column(name = "plan", columnDefinition = "TEXT")
    private String plan;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(name = "is_signed", nullable = false)
    private Boolean isSigned;

    @Column(name = "signed_by")
    private UUID signedBy;

    @Column(name = "signed_at")
    private Instant signedAt;

    @Column(name = "signature_hash", length = 256)
    private String signatureHash;

    @Column(name = "document_object_key", length = 512)
    private String documentObjectKey;

    @Column(name = "amended_from_note_id")
    private UUID amendedFromNoteId;

    @Column(name = "amendment_reason", length = 500)
    private String amendmentReason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
