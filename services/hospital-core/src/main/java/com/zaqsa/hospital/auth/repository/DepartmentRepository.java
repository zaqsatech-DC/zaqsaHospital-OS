package com.zaqsa.hospital.auth.repository;

import com.zaqsa.hospital.auth.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    List<Department> findAllByBranchIdOrderByNameAsc(Long branchId);

    Optional<Department> findByIdAndBranchId(Long id, Long branchId);

    boolean existsByBranchIdAndCode(Long branchId, String code);
}
