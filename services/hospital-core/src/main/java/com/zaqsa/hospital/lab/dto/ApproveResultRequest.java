package com.zaqsa.hospital.lab.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveResultRequest {

    @NotNull(message = "approvedBy is required")
    private Long approvedBy;

    private String reportUrl;

    private String comments;
}
