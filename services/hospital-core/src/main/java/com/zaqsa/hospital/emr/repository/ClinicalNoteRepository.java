package com.zaqsa.hospital.emr.repository;

import com.zaqsa.hospital.emr.entity.ClinicalNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ClinicalNoteRepository extends JpaRepository<ClinicalNote, UUID> {

    Optional<ClinicalNote> findByIdAndTenantId(UUID id, String tenantId);

    Optional<ClinicalNote> findByNoteGroupIdAndTenantIdAndIsCurrentTrue(UUID noteGroupId, String tenantId);

    List<ClinicalNote> findByEncounterIdAndTenantIdAndIsCurrentTrueOrderByCreatedAtDesc(UUID encounterId, String tenantId);

    List<ClinicalNote> findByNoteGroupIdAndTenantIdOrderByVersionAsc(UUID noteGroupId, String tenantId);
}
