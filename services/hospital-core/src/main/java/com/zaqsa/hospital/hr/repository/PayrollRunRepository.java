package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.PayrollRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollRunRepository extends JpaRepository<PayrollRun, Long> {

    Optional<PayrollRun> findByIdAndTenantId(Long id, Long tenantId);

    Optional<PayrollRun> findByTenantIdAndPeriodYearAndPeriodMonth(Long tenantId, Integer periodYear, Integer periodMonth);

    List<PayrollRun> findAllByTenantIdOrderByPeriodYearDescPeriodMonthDesc(Long tenantId);
}
