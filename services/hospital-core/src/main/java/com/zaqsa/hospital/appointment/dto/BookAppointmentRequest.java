package com.zaqsa.hospital.appointment.dto;

import com.zaqsa.hospital.appointment.entity.AppointmentSource;
import com.zaqsa.hospital.appointment.entity.AppointmentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookAppointmentRequest {

    @NotNull(message = "Patient ID is required")
    private Long patientId;

    @NotBlank(message = "Patient UHID is required")
    private String patientUhid;

    @NotNull(message = "Doctor ID is required")
    private Long doctorId;

    private String doctorName;

    @NotNull(message = "Department ID is required")
    private Long departmentId;

    private String departmentName;

    @NotNull(message = "Slot ID is required")
    private Long slotId;

    @NotNull(message = "Appointment type is required")
    private AppointmentType appointmentType;

    @Builder.Default
    private AppointmentSource source = AppointmentSource.ONLINE_PORTAL;

    @NotBlank(message = "Branch ID is required")
    private String branchId;

    private String chiefComplaint;
    private String notes;

    @Builder.Default
    private Boolean isUrgent = false;

    private Long referringDoctorId;
    private Long followUpOfId;
    private String createdBy;
}
