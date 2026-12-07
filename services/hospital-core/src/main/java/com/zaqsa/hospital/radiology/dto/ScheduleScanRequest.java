package com.zaqsa.hospital.radiology.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleScanRequest {

    @NotNull(message = "scheduledAt is required")
    private LocalDateTime scheduledAt;

    private Long radiologistId;
}
