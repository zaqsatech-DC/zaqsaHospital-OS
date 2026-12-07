package com.zaqsa.hospital.appointment.dto;

import com.zaqsa.hospital.appointment.entity.AppointmentStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateStatusRequest {

    @NotNull(message = "Status is required")
    private AppointmentStatus status;

    private String reason;
    private String updatedBy;
}
