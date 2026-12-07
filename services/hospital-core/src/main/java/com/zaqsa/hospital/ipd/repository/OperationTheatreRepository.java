package com.zaqsa.hospital.ipd.repository;

import com.zaqsa.hospital.ipd.entity.OperationTheatre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OperationTheatreRepository extends JpaRepository<OperationTheatre, UUID> {

    Optional<OperationTheatre> findByIdAndTenantId(UUID id, String tenantId);

    List<OperationTheatre> findByTenantIdAndIsActiveTrueOrderByNameAsc(String tenantId);
}
