package com.zaqsa.hospital.hr.dto;

import com.zaqsa.hospital.hr.entity.RosterStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffRosterDto {
    private Long id;
    private Long staffId;
    private Long shiftId;
    private LocalDate rosterDate;
    private RosterStatus status;
    private LocalDateTime checkIn;
    private LocalDateTime checkOut;
    private Long overrideBy;
}
