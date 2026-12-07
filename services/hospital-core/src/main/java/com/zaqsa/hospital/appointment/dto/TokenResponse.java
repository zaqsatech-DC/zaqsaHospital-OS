package com.zaqsa.hospital.appointment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponse {

    private Long appointmentId;
    private String appointmentNumber;
    private Long departmentId;
    private String departmentName;
    private Long doctorId;
    private LocalDate date;
    private Integer tokenNumber;
    private String formattedToken;
}
