package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.HousekeepingTask;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HousekeepingTaskCreateDto {

    @NotNull(message = "Branch ID is required")
    private Long branchId;

    @NotBlank(message = "Location is required")
    private String location;

    @NotNull(message = "Task type is required")
    private HousekeepingTask.TaskType taskType;

    @NotNull(message = "Trigger type is required")
    private HousekeepingTask.TriggerType triggerType;

    private Long bedId;
}
