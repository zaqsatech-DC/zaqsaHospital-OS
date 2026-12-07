package com.zaqsa.hospital.lab.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnterResultRequest {

    @NotNull(message = "enteredBy is required")
    private Long enteredBy;

    @NotEmpty(message = "parameters list cannot be empty")
    @Valid
    private List<ResultParameter> parameters;

    private Boolean isAmendment;

    private String amendmentReason;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResultParameter {
        @NotBlank(message = "parameter name is required")
        private String name;

        @NotBlank(message = "parameter value is required")
        private String value;

        private String unit;

        private String normalRange;

        private Boolean isAbnormal;

        private Boolean isCritical;
    }
}
