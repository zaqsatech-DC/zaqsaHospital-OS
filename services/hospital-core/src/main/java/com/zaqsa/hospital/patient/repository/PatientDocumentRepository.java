package com.zaqsa.hospital.patient.repository;

import com.zaqsa.hospital.patient.entity.PatientDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientDocumentRepository extends JpaRepository<PatientDocument, UUID> {

    List<PatientDocument> findByPatientIdAndTenantIdAndActiveTrueOrderByCreatedAtDesc(UUID patientId, String tenantId);

    Optional<PatientDocument> findByIdAndPatientIdAndTenantId(UUID id, UUID patientId, String tenantId);

    Optional<PatientDocument> findTopByPatientIdAndTenantIdAndDocumentTypeAndActiveTrueOrderByCreatedAtDesc(
            UUID patientId,
            String tenantId,
            PatientDocument.DocumentType documentType
    );
}
