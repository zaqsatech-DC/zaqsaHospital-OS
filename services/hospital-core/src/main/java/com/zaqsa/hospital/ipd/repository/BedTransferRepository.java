package com.zaqsa.hospital.ipd.repository;

import com.zaqsa.hospital.ipd.entity.BedTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BedTransferRepository extends JpaRepository<BedTransfer, UUID> {

    List<BedTransfer> findByTenantIdAndAdmissionIdOrderByTransferredAtDesc(String tenantId, UUID admissionId);
}
