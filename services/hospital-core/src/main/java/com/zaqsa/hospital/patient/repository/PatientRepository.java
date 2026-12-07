package com.zaqsa.hospital.patient.repository;

import com.zaqsa.hospital.patient.entity.Patient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PatientRepository extends JpaRepository<Patient, UUID> {

    Optional<Patient> findByIdAndTenantId(UUID id, String tenantId);

    Optional<Patient> findByUhidAndTenantId(String uhid, String tenantId);

    List<Patient> findByPhoneAndTenantId(String phone, String tenantId);

    Optional<Patient> findByAbhaNumberAndTenantId(String abhaNumber, String tenantId);

    List<Patient> findByTenantIdAndStatusNotOrderByCreatedAtDesc(String tenantId, Patient.PatientStatus excludedStatus);

    @Query("""
        SELECT p FROM Patient p
        WHERE p.tenantId = :tenantId
          AND p.status <> 'MERGED'
          AND (
               LOWER(p.firstName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(p.lastName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(CONCAT(p.firstName, ' ', p.lastName)) LIKE LOWER(CONCAT('%', :query, '%'))
            OR UPPER(p.uhid) LIKE UPPER(CONCAT('%', :query, '%'))
            OR (:query <> '' AND p.phone IS NOT NULL AND p.phone LIKE CONCAT('%', :query, '%'))
            OR (:query <> '' AND p.abhaNumber IS NOT NULL AND p.abhaNumber LIKE CONCAT('%', :query, '%'))
            OR (:query <> '' AND p.temporaryIdentifier IS NOT NULL AND UPPER(p.temporaryIdentifier) LIKE UPPER(CONCAT('%', :query, '%')))
          )
        """)
    Page<Patient> searchByName(@Param("tenantId") String tenantId,
                               @Param("query") String query,
                               Pageable pageable);

    @Query("""
        SELECT p FROM Patient p
        WHERE p.tenantId = :tenantId
          AND p.status <> 'MERGED'
          AND (
               (:phone IS NOT NULL AND :phone <> '' AND :firstName IS NOT NULL AND :firstName <> ''
                AND p.phone = :phone AND LOWER(p.firstName) = LOWER(:firstName)
                AND (:dob IS NULL OR p.dateOfBirth IS NULL OR p.dateOfBirth = :dob))
            OR (:firstName IS NOT NULL AND :firstName <> '' AND :lastName IS NOT NULL AND :lastName <> '' AND :dob IS NOT NULL
                AND LOWER(p.firstName) = LOWER(:firstName) AND LOWER(p.lastName) = LOWER(:lastName) AND p.dateOfBirth = :dob)
            OR (:abhaNumber IS NOT NULL AND :abhaNumber <> '' AND p.abhaNumber = :abhaNumber)
            OR (:nationalIdNumber IS NOT NULL AND :nationalIdNumber <> '' AND :nationalIdType IS NOT NULL AND :nationalIdType <> ''
                AND p.nationalIdNumber = :nationalIdNumber AND p.nationalIdType = :nationalIdType)
          )
        """)
    List<Patient> findPotentialDuplicates(@Param("tenantId") String tenantId,
                                          @Param("firstName") String firstName,
                                          @Param("lastName") String lastName,
                                          @Param("dob") LocalDate dob,
                                          @Param("phone") String phone,
                                          @Param("abhaNumber") String abhaNumber,
                                          @Param("nationalIdType") String nationalIdType,
                                          @Param("nationalIdNumber") String nationalIdNumber);

    @Query(value = """
        SELECT MAX(CAST(SUBSTRING(uhid, LENGTH(:prefix) + 1) AS UNSIGNED))
        FROM patients
        WHERE tenant_id = :tenantId
          AND uhid LIKE CONCAT(:prefix, '%')
        """, nativeQuery = true)
    Long findMaxUhidSequenceByPrefix(@Param("tenantId") String tenantId,
                                     @Param("prefix") String prefix);

    boolean existsByUhidAndTenantId(String uhid, String tenantId);

    boolean existsByTemporaryIdentifierAndTenantId(String temporaryIdentifier, String tenantId);
}
