package com.zaqsa.patient.event;

import com.zaqsa.patient.entity.Patient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class PatientEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${zaqsa.patient.rabbitmq.exchange:patient.events}")
    private String exchange;

    @Value("${zaqsa.patient.rabbitmq.routing-key.registered:patient.registered}")
    private String registeredRoutingKey;

    @Value("${zaqsa.patient.rabbitmq.routing-key.updated:patient.updated}")
    private String updatedRoutingKey;

    public void publishPatientRegistered(Patient patient) {
        PatientRegisteredEvent event = buildEvent(patient, "PATIENT_REGISTERED");
        log.info("Publishing PatientRegisteredEvent for uhid={} tenantId={}", patient.getUhid(), patient.getTenantId());
        rabbitTemplate.convertAndSend(exchange, registeredRoutingKey, event);
    }

    public void publishPatientUpdated(Patient patient) {
        PatientRegisteredEvent event = buildEvent(patient, "PATIENT_UPDATED");
        log.info("Publishing PatientUpdatedEvent for uhid={} tenantId={}", patient.getUhid(), patient.getTenantId());
        rabbitTemplate.convertAndSend(exchange, updatedRoutingKey, event);
    }

    private PatientRegisteredEvent buildEvent(Patient patient, String eventType) {
        return PatientRegisteredEvent.builder()
                .eventId(UUID.randomUUID())
                .eventType(eventType)
                .tenantId(patient.getTenantId())
                .branchId(patient.getBranchId())
                .patientId(patient.getId())
                .uhid(patient.getUhid())
                .firstName(patient.getFirstName())
                .lastName(patient.getLastName())
                .dateOfBirth(patient.getDateOfBirth())
                .gender(patient.getGender())
                .phone(patient.getPhone())
                .email(patient.getEmail())
                .abhaNumber(patient.getAbhaNumber())
                .occurredAt(Instant.now())
                .build();
    }
}
