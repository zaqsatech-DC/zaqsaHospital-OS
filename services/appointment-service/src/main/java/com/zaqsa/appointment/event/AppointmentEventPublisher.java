package com.zaqsa.appointment.event;

import com.zaqsa.appointment.config.RabbitMQConfig;
import com.zaqsa.appointment.entity.Appointment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class AppointmentEventPublisher {

    private final RabbitTemplate rabbitTemplate;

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

        try {
            rabbitTemplate.convertAndSend(
                    RabbitMQConfig.APPOINTMENT_EXCHANGE,
                    RabbitMQConfig.APPOINTMENT_CONFIRMED_ROUTING_KEY,
                    event
            );
            log.info("Published appointment.confirmed event for appointmentId={}, appointmentNumber={}",
                    appointment.getId(), appointment.getAppointmentNumber());
        } catch (Exception ex) {
            log.error("Failed to publish appointment.confirmed event for appointmentId={}: {}",
                    appointment.getId(), ex.getMessage(), ex);
        }
    }
}
