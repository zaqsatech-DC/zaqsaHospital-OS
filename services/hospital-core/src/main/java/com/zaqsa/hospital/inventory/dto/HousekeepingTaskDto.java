package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.HousekeepingTask;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HousekeepingTaskDto {
    private Long id;
    private Long branchId;
    private String location;
    private HousekeepingTask.TaskType taskType;
    private HousekeepingTask.TriggerType triggerType;
    private HousekeepingTask.Status status;
    private Long assignedTo;
    private LocalDateTime assignedAt;
    private LocalDateTime completedAt;
    private Long inspectedBy;
    private LocalDateTime inspectedAt;
    private Long bedId;
    private LocalDateTime createdAt;
}
