package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.HousekeepingTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HousekeepingTaskRepository extends JpaRepository<HousekeepingTask, Long> {

    List<HousekeepingTask> findByBranchIdOrderByCreatedAtDesc(Long branchId);

    List<HousekeepingTask> findByBranchIdAndStatusOrderByCreatedAtDesc(Long branchId, HousekeepingTask.Status status);

    List<HousekeepingTask> findByBedIdOrderByCreatedAtDesc(Long bedId);
}
