package com.zaqsa.hospital.appointment.event;

import com.zaqsa.hospital.appointment.entity.AppointmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentConfirmedEvent implements Serializable {

    private Long appointmentId;
    private String appointmentNumber;
    private String tenantId;
    private String branchId;
    private Long patientId;
    private String patientUhid;
    private Long doctorId;
    private String doctorName;
    private Long departmentId;
    private String departmentName;
    private Long slotId;
    private LocalDate appointmentDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private AppointmentType appointmentType;
    private Integer tokenNumber;
    private LocalDateTime confirmedAt;
}
