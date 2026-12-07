package com.zaqsa.hospital.appointment.event;

import com.zaqsa.hospital.appointment.entity.Appointment;
import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentEventPublisher {

    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    public void publishAppointmentConfirmed(Appointment appointment) {
        AppointmentConfirmedEvent event = AppointmentConfirmedEvent.builder()
                .appointmentId(appointment.getId())
                .appointmentNumber(appointment.getAppointmentNumber())
                .tenantId(appointment.getTenantId())
                .branchId(appointment.getBranchId())
                .patientId(appointment.getPatientId())
                .patientUhid(appointment.getPatientUhid())
                .doctorId(appointment.getDoctorId())
                .doctorName(appointment.getDoctorName())
                .departmentId(appointment.getDepartmentId())
                .departmentName(appointment.getDepartmentName())
                .slotId(appointment.getSlot() != null ? appointment.getSlot().getId() : null)
                .appointmentDate(appointment.getAppointmentDate())
                .startTime(appointment.getSlot() != null ? appointment.getSlot().getStartTime() : null)
                .endTime(appointment.getSlot() != null ? appointment.getSlot().getEndTime() : null)
                .appointmentType(appointment.getAppointmentType())
                .tokenNumber(appointment.getTokenNumber())
                .confirmedAt(LocalDateTime.now())
                .build();

        rabbitPublisher.publish(
                RabbitMQConfig.APPOINTMENT_EXCHANGE,
                RabbitMQConfig.RK_APPOINTMENT_CONFIRMED,
                event
        );
        log.info("Queued appointment.confirmed event for appointmentId={}, appointmentNumber={}",
                appointment.getId(), appointment.getAppointmentNumber());
    }
}
