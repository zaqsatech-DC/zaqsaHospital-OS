package com.zaqsa.hospital.appointment.dto;

import com.zaqsa.hospital.appointment.entity.AppointmentType;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlotDto {

    private Long id;
    private String tenantId;

    @NotBlank(message = "Branch ID is required")
    private String branchId;

    @NotNull(message = "Doctor ID is required")
    private Long doctorId;

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    @NotNull(message = "Slot date is required")
    @FutureOrPresent(message = "Slot date cannot be in the past")
    private LocalDate slotDate;

    @NotNull(message = "Start time is required")
    private LocalTime startTime;

    @NotNull(message = "End time is required")
    private LocalTime endTime;

    @Min(value = 1, message = "Max capacity must be at least 1")
    @Builder.Default
    private Integer maxCapacity = 1;

    @Builder.Default
    private Integer bookedCount = 0;

    @Builder.Default
    private Boolean isBlocked = false;

    private String blockReason;

    @Builder.Default
    private AppointmentType slotType = AppointmentType.SCHEDULED;

    private Integer availableCapacity;
    private String createdBy;
}
