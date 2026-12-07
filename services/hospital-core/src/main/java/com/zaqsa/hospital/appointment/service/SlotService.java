package com.zaqsa.hospital.appointment.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.appointment.dto.SlotDto;
import com.zaqsa.hospital.appointment.entity.AppointmentSlot;
import com.zaqsa.hospital.appointment.entity.AppointmentType;
import com.zaqsa.hospital.appointment.exception.SlotUnavailableException;
import com.zaqsa.hospital.appointment.mapper.AppointmentMapper;
import com.zaqsa.hospital.appointment.repository.AppointmentSlotRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SlotService {

    private final AppointmentSlotRepository slotRepository;
    private final AppointmentMapper mapper;

    @Transactional
    public List<SlotDto> createSlots(List<SlotDto> slotRequests) {
        String tenantId = TenantContext.getCurrentTenant();
        List<AppointmentSlot> toSave = new ArrayList<>();

        for (SlotDto dto : slotRequests) {
            if (!dto.getEndTime().isAfter(dto.getStartTime())) {
                throw new IllegalArgumentException("Slot endTime must be after startTime");
            }

            AppointmentSlot slot = AppointmentSlot.builder()
                    .tenantId(tenantId)
                    .branchId(dto.getBranchId())
                    .doctorId(dto.getDoctorId())
                    .departmentId(dto.getDepartmentId())
                    .slotDate(dto.getSlotDate())
                    .startTime(dto.getStartTime())
                    .endTime(dto.getEndTime())
                    .maxCapacity(dto.getMaxCapacity() != null ? dto.getMaxCapacity() : 1)
                    .bookedCount(0)
                    .isBlocked(false)
                    .slotType(dto.getSlotType() != null ? dto.getSlotType() : AppointmentType.SCHEDULED)
                    .createdBy(dto.getCreatedBy())
                    .build();
            toSave.add(slot);
        }

        List<AppointmentSlot> saved = slotRepository.saveAll(toSave);
        log.info("Created {} appointment slots for tenant={}", saved.size(), tenantId);
        return mapper.toSlotDtoList(saved);
    }

    @Transactional(readOnly = true)
    public List<SlotDto> getAvailableSlots(Long doctorId, LocalDate date) {
        String tenantId = TenantContext.getCurrentTenant();
        List<AppointmentSlot> slots = slotRepository.findAvailableSlots(tenantId, doctorId, date);
        return mapper.toSlotDtoList(slots);
    }

    @Transactional
    public SlotDto blockSlot(Long slotId, String reason) {
        String tenantId = TenantContext.getCurrentTenant();
        AppointmentSlot slot = slotRepository.lockSlot(slotId, tenantId)
                .orElseThrow(() -> new SlotUnavailableException("Slot not found: " + slotId));

        slot.setIsBlocked(true);
        slot.setBlockReason(reason != null ? reason : "Blocked by administrator");
        AppointmentSlot saved = slotRepository.save(slot);

        log.info("Blocked slotId={} for tenant={}, reason={}", slotId, tenantId, saved.getBlockReason());
        return mapper.toSlotDto(saved);
    }
}
