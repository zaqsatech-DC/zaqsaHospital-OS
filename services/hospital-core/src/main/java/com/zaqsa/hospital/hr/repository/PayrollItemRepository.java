package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.PayrollItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PayrollItemRepository extends JpaRepository<PayrollItem, Long> {

    List<PayrollItem> findAllByPayrollRunId(Long payrollRunId);

    List<PayrollItem> findAllByStaffId(Long staffId);

    Optional<PayrollItem> findByPayrollRunIdAndStaffId(Long payrollRunId, Long staffId);
}
