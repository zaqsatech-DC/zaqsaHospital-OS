package com.zaqsa.hr.repository;

import com.zaqsa.hr.entity.Shift;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ShiftRepository extends JpaRepository<Shift, Long> {

    Optional<Shift> findByIdAndTenantId(Long id, Long tenantId);

    List<Shift> findAllByTenantId(Long tenantId);
}
