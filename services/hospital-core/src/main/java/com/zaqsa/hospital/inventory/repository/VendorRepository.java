package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.Vendor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VendorRepository extends JpaRepository<Vendor, Long> {

    List<Vendor> findByTenantId(Long tenantId);

    List<Vendor> findByTenantIdAndIsActiveTrue(Long tenantId);

    Optional<Vendor> findByIdAndTenantId(Long id, Long tenantId);
}
