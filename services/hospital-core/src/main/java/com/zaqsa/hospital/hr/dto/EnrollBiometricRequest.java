package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.BiometricFinger;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnrollBiometricRequest {

    @NotNull(message = "staffId is required")
    private Long staffId;

    private BiometricFinger fingerIndex;

    private String biometricToken;

    private String sampleTemplate;

    private String deviceId;
}
