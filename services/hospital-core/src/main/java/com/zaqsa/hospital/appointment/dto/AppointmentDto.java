package com.zaqsa.hospital.appointment.dto;

import com.zaqsa.hospital.appointment.entity.AppointmentSource;
import com.zaqsa.hospital.appointment.entity.AppointmentStatus;
import com.zaqsa.hospital.appointment.entity.AppointmentType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentDto {

    private Long id;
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
    private String appointmentNumber;
    private Integer tokenNumber;
    private AppointmentType appointmentType;
    private AppointmentStatus status;
    private AppointmentSource source;
    private String chiefComplaint;
    private String notes;
    private String cancellationReason;
    private LocalDateTime checkedInAt;
    private LocalDateTime completedAt;
    private Long rescheduledFromId;
    private Boolean isUrgent;
    private Long referringDoctorId;
    private Long followUpOfId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;
    private String updatedBy;
}
