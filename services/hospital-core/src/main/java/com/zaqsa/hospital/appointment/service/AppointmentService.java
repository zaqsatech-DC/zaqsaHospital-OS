package com.zaqsa.hospital.appointment.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.appointment.dto.*;
import com.zaqsa.hospital.appointment.entity.Appointment;
import com.zaqsa.hospital.appointment.entity.AppointmentSlot;
import com.zaqsa.hospital.appointment.entity.AppointmentStatus;
import com.zaqsa.hospital.appointment.event.AppointmentEventPublisher;
import com.zaqsa.hospital.appointment.exception.AppointmentNotFoundException;
import com.zaqsa.hospital.appointment.exception.SlotUnavailableException;
import com.zaqsa.hospital.appointment.mapper.AppointmentMapper;
import com.zaqsa.hospital.appointment.repository.AppointmentRepository;
import com.zaqsa.hospital.appointment.repository.AppointmentSlotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final AppointmentSlotRepository slotRepository;
    private final AppointmentEventPublisher eventPublisher;
    private final AppointmentMapper mapper;

    private static final List<AppointmentStatus> ACTIVE_QUEUE_STATUSES = List.of(
            AppointmentStatus.CONFIRMED,
            AppointmentStatus.CHECKED_IN,
            AppointmentStatus.IN_PROGRESS
    );

    @Transactional
    public AppointmentDto book(BookAppointmentRequest request) {
        String tenantId = TenantContext.getCurrentTenant();

        // Acquire PESSIMISTIC_WRITE lock on slot to prevent double-booking
        AppointmentSlot slot = slotRepository.lockSlot(request.getSlotId(), tenantId)
                .orElseThrow(() -> new SlotUnavailableException("Appointment slot not found: " + request.getSlotId()));

        if (!slot.isAvailable()) {
            throw new SlotUnavailableException(
                    "Slot " + slot.getId() + " is unavailable (blocked=" + slot.getIsBlocked()
                            + ", booked=" + slot.getBookedCount() + "/" + slot.getMaxCapacity() + ")"
            );
        }

        slot.incrementBookedCount();
        slotRepository.save(slot);

        String appointmentNumber = generateAppointmentNumber(request.getBranchId(), slot.getSlotDate());

        Appointment appointment = Appointment.builder()
                .tenantId(tenantId)
                .branchId(request.getBranchId())
                .patientId(request.getPatientId())
                .patientUhid(request.getPatientUhid())
                .doctorId(request.getDoctorId())
                .doctorName(request.getDoctorName())
                .departmentId(request.getDepartmentId())
                .departmentName(request.getDepartmentName())
                .slot(slot)
                .appointmentDate(slot.getSlotDate())
                .appointmentNumber(appointmentNumber)
                .appointmentType(request.getAppointmentType())
                .status(AppointmentStatus.CONFIRMED)
                .source(request.getSource())
                .chiefComplaint(request.getChiefComplaint())
                .notes(request.getNotes())
                .isUrgent(Boolean.TRUE.equals(request.getIsUrgent()))
                .referringDoctorId(request.getReferringDoctorId())
                .followUpOfId(request.getFollowUpOfId())
                .createdBy(request.getCreatedBy())
                .build();

        Appointment saved = appointmentRepository.save(appointment);
        log.info("Booked appointment id={}, number={}, slotId={}, tenant={}",
                saved.getId(), saved.getAppointmentNumber(), slot.getId(), tenantId);

        eventPublisher.publishAppointmentConfirmed(saved);
        return mapper.toAppointmentDto(saved);
    }

    @Transactional(readOnly = true)
    public AppointmentDto getById(Long id) {
        String tenantId = TenantContext.getCurrentTenant();
        Appointment appointment = appointmentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException(id));
        return mapper.toAppointmentDto(appointment);
    }

    @Transactional
    public AppointmentDto cancel(Long id, String reason, String updatedBy) {
        String tenantId = TenantContext.getCurrentTenant();
        Appointment appointment = appointmentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException(id));

        if (appointment.getStatus() == AppointmentStatus.COMPLETED
                || appointment.getStatus() == AppointmentStatus.CANCELLED) {
            throw new IllegalStateException("Cannot cancel appointment in status: " + appointment.getStatus());
        }

        if (appointment.getSlot() != null) {
            AppointmentSlot slot = slotRepository.lockSlot(appointment.getSlot().getId(), tenantId)
                    .orElse(null);
            if (slot != null) {
                slot.decrementBookedCount();
                slotRepository.save(slot);
            }
        }

        appointment.setStatus(AppointmentStatus.CANCELLED);
        appointment.setCancellationReason(reason);
        appointment.setUpdatedBy(updatedBy);

        Appointment saved = appointmentRepository.save(appointment);
        log.info("Cancelled appointment id={}, tenant={}", id, tenantId);
        return mapper.toAppointmentDto(saved);
    }

    @Transactional
    public AppointmentDto reschedule(Long id, RescheduleRequest request) {
        String tenantId = TenantContext.getCurrentTenant();
        Appointment existing = appointmentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException(id));

        if (existing.getStatus() == AppointmentStatus.COMPLETED
                || existing.getStatus() == AppointmentStatus.CANCELLED) {
            throw new IllegalStateException("Cannot reschedule appointment in status: " + existing.getStatus());
        }

        // Lock and validate new slot
        AppointmentSlot newSlot = slotRepository.lockSlot(request.getNewSlotId(), tenantId)
                .orElseThrow(() -> new SlotUnavailableException("Target slot not found: " + request.getNewSlotId()));

        if (!newSlot.isAvailable()) {
            throw new SlotUnavailableException(newSlot.getId());
        }

        // Release old slot
        if (existing.getSlot() != null) {
            AppointmentSlot oldSlot = slotRepository.lockSlot(existing.getSlot().getId(), tenantId).orElse(null);
            if (oldSlot != null) {
                oldSlot.decrementBookedCount();
                slotRepository.save(oldSlot);
            }
        }

        // Mark existing as RESCHEDULED
        existing.setStatus(AppointmentStatus.RESCHEDULED);
        existing.setCancellationReason(request.getReason());
        existing.setUpdatedBy(request.getUpdatedBy());
        appointmentRepository.save(existing);

        // Book new slot
        newSlot.incrementBookedCount();
        slotRepository.save(newSlot);

        Appointment rescheduled = Appointment.builder()
                .tenantId(tenantId)
                .branchId(existing.getBranchId())
                .patientId(existing.getPatientId())
                .patientUhid(existing.getPatientUhid())
                .doctorId(newSlot.getDoctorId())
                .doctorName(existing.getDoctorName())
                .departmentId(newSlot.getDepartmentId())
                .departmentName(existing.getDepartmentName())
                .slot(newSlot)
                .appointmentDate(newSlot.getSlotDate())
                .appointmentNumber(generateAppointmentNumber(existing.getBranchId(), newSlot.getSlotDate()))
                .appointmentType(existing.getAppointmentType())
                .status(AppointmentStatus.CONFIRMED)
                .source(existing.getSource())
                .chiefComplaint(existing.getChiefComplaint())
                .notes(existing.getNotes())
                .rescheduledFromId(existing.getId())
                .isUrgent(existing.getIsUrgent())
                .referringDoctorId(existing.getReferringDoctorId())
                .followUpOfId(existing.getFollowUpOfId())
                .createdBy(request.getUpdatedBy())
                .build();

        Appointment saved = appointmentRepository.save(rescheduled);
        log.info("Rescheduled appointment oldId={} -> newId={}, newSlotId={}", id, saved.getId(), newSlot.getId());

        eventPublisher.publishAppointmentConfirmed(saved);
        return mapper.toAppointmentDto(saved);
    }

    @Transactional
    public AppointmentDto checkIn(Long id, String updatedBy) {
        String tenantId = TenantContext.getCurrentTenant();
        Appointment appointment = appointmentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException(id));

        if (appointment.getStatus() != AppointmentStatus.CONFIRMED
                && appointment.getStatus() != AppointmentStatus.PENDING) {
            throw new IllegalStateException("Only PENDING or CONFIRMED appointments can be checked in");
        }

        if (appointment.getTokenNumber() == null) {
            Integer nextToken = generateNextTokenNumber(
                    tenantId, appointment.getDepartmentId(), appointment.getAppointmentDate()
            );
            appointment.setTokenNumber(nextToken);
        }

        appointment.setStatus(AppointmentStatus.CHECKED_IN);
        appointment.setCheckedInAt(LocalDateTime.now());
        appointment.setUpdatedBy(updatedBy);

        Appointment saved = appointmentRepository.save(appointment);
        log.info("Checked in appointment id={}, token={}", saved.getId(), saved.getTokenNumber());
        return mapper.toAppointmentDto(saved);
    }

    @Transactional
    public AppointmentDto complete(Long id, String updatedBy) {
        String tenantId = TenantContext.getCurrentTenant();
        Appointment appointment = appointmentRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException(id));

        if (appointment.getStatus() != AppointmentStatus.CHECKED_IN
                && appointment.getStatus() != AppointmentStatus.IN_PROGRESS) {
            throw new IllegalStateException("Only CHECKED_IN or IN_PROGRESS appointments can be completed");
        }

        appointment.setStatus(AppointmentStatus.COMPLETED);
        appointment.setCompletedAt(LocalDateTime.now());
        appointment.setUpdatedBy(updatedBy);

        Appointment saved = appointmentRepository.save(appointment);
        log.info("Completed appointment id={}", saved.getId());
        return mapper.toAppointmentDto(saved);
    }

    @Transactional
    public AppointmentDto updateStatus(Long id, UpdateStatusRequest request) {
        return switch (request.getStatus()) {
            case CHECKED_IN -> checkIn(id, request.getUpdatedBy());
            case COMPLETED -> complete(id, request.getUpdatedBy());
            case CANCELLED -> cancel(id, request.getReason(), request.getUpdatedBy());
            default -> {
                String tenantId = TenantContext.getCurrentTenant();
                Appointment appointment = appointmentRepository.findByIdAndTenantId(id, tenantId)
                        .orElseThrow(() -> new AppointmentNotFoundException(id));
                appointment.setStatus(request.getStatus());
                appointment.setUpdatedBy(request.getUpdatedBy());
                yield mapper.toAppointmentDto(appointmentRepository.save(appointment));
            }
        };
    }

    @Transactional
    public TokenResponse generateToken(Long appointmentId) {
        String tenantId = TenantContext.getCurrentTenant();
        Appointment appointment = appointmentRepository.findByIdAndTenantId(appointmentId, tenantId)
                .orElseThrow(() -> new AppointmentNotFoundException(appointmentId));

        if (appointment.getTokenNumber() == null) {
            Integer nextToken = generateNextTokenNumber(
                    tenantId, appointment.getDepartmentId(), appointment.getAppointmentDate()
            );
            appointment.setTokenNumber(nextToken);
            appointmentRepository.save(appointment);
        }

        String formattedToken = String.format("D%d-%03d", appointment.getDepartmentId(), appointment.getTokenNumber());

        return TokenResponse.builder()
                .appointmentId(appointment.getId())
                .appointmentNumber(appointment.getAppointmentNumber())
                .departmentId(appointment.getDepartmentId())
                .departmentName(appointment.getDepartmentName())
                .doctorId(appointment.getDoctorId())
                .date(appointment.getAppointmentDate())
                .tokenNumber(appointment.getTokenNumber())
                .formattedToken(formattedToken)
                .build();
    }

    @Transactional(readOnly = true)
    public List<AppointmentDto> getDepartmentQueue(Long departmentId, LocalDate date) {
        String tenantId = TenantContext.getCurrentTenant();
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<Appointment> queue = appointmentRepository.findDepartmentQueue(
                tenantId, departmentId, targetDate, ACTIVE_QUEUE_STATUSES
        );
        return mapper.toAppointmentDtoList(queue);
    }

    @Transactional(readOnly = true)
    public List<AppointmentDto> getDoctorAppointments(Long doctorId, LocalDate date) {
        String tenantId = TenantContext.getCurrentTenant();
        LocalDate targetDate = date != null ? date : LocalDate.now();
        List<Appointment> appointments = appointmentRepository
                .findByTenantIdAndDoctorIdAndAppointmentDateOrderByCreatedAtAsc(tenantId, doctorId, targetDate);
        return mapper.toAppointmentDtoList(appointments);
    }

    private Integer generateNextTokenNumber(String tenantId, Long departmentId, LocalDate date) {
        Integer maxToken = appointmentRepository.findMaxTokenNumberForDepartmentAndDate(tenantId, departmentId, date);
        return (maxToken != null ? maxToken : 0) + 1;
    }

    private String generateAppointmentNumber(String branchId, LocalDate date) {
        String datePart = date.format(DateTimeFormatter.BASIC_ISO_DATE);
        String randomSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        return "APT-" + branchId + "-" + datePart + "-" + randomSuffix;
    }
}
