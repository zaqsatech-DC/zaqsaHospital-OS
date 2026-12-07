package com.zaqsa.hospital.hr.service;

import com.zaqsa.hospital.hr.config.TenantContext;
import com.zaqsa.hospital.hr.dto.AssignShiftRequest;
import com.zaqsa.hospital.hr.dto.ShiftDto;
import com.zaqsa.hospital.hr.dto.StaffRosterDto;
import com.zaqsa.hospital.hr.entity.RosterStatus;
import com.zaqsa.hospital.hr.entity.Shift;
import com.zaqsa.hospital.hr.entity.StaffProfile;
import com.zaqsa.hospital.hr.entity.StaffRoster;
import com.zaqsa.hospital.hr.exception.DuplicateResourceException;
import com.zaqsa.hospital.hr.exception.InvalidHrStateException;
import com.zaqsa.hospital.hr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.hr.mapper.HrMapper;
import com.zaqsa.hospital.hr.repository.ShiftRepository;
import com.zaqsa.hospital.hr.repository.StaffProfileRepository;
import com.zaqsa.hospital.hr.repository.StaffRosterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RosterService {

    private final ShiftRepository shiftRepository;
    private final StaffRosterRepository rosterRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final HrMapper hrMapper;

    @Transactional
    public ShiftDto createShift(ShiftDto request) {
        Long tenantId = TenantContext.getTenantId();
        Shift shift = Shift.builder()
                .tenantId(tenantId)
                .name(request.getName())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .isNightShift(Boolean.TRUE.equals(request.getIsNightShift()))
                .build();
        return hrMapper.toDto(shiftRepository.save(shift));
    }

    @Transactional(readOnly = true)
    public List<ShiftDto> listShifts() {
        return hrMapper.toShiftDtoList(shiftRepository.findAllByTenantId(TenantContext.getTenantId()));
    }

    @Transactional
    public StaffRosterDto assignShift(AssignShiftRequest request) {
        Long tenantId = TenantContext.getTenantId();

        StaffProfile staff = staffProfileRepository.findByIdAndTenantId(request.getStaffId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + request.getStaffId()));
        if (Boolean.FALSE.equals(staff.getIsActive())) {
            throw new InvalidHrStateException("Cannot assign shift to inactive staff: " + request.getStaffId());
        }

        shiftRepository.findByIdAndTenantId(request.getShiftId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift not found: " + request.getShiftId()));

        StaffRoster roster = rosterRepository.findByStaffIdAndRosterDate(request.getStaffId(), request.getRosterDate())
                .map(existing -> {
                    if (request.getOverrideBy() == null) {
                        throw new DuplicateResourceException("Roster already assigned for staffId="
                                + request.getStaffId() + " on " + request.getRosterDate());
                    }
                    existing.setShiftId(request.getShiftId());
                    existing.setOverrideBy(request.getOverrideBy());
                    return existing;
                })
                .orElseGet(() -> StaffRoster.builder()
                        .staffId(request.getStaffId())
                        .shiftId(request.getShiftId())
                        .rosterDate(request.getRosterDate())
                        .status(RosterStatus.SCHEDULED)
                        .overrideBy(request.getOverrideBy())
                        .build());

        StaffRoster saved = rosterRepository.save(roster);
        log.info("Assigned shiftId={} to staffId={} on date={}", saved.getShiftId(), saved.getStaffId(), saved.getRosterDate());
        return hrMapper.toDto(saved);
    }

    @Transactional
    public StaffRosterDto checkIn(Long rosterId) {
        Long tenantId = TenantContext.getTenantId();
        StaffRoster roster = rosterRepository.findByIdAndTenantId(rosterId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Roster entry not found: " + rosterId));

        if (roster.getStatus() != RosterStatus.SCHEDULED) {
            throw new InvalidHrStateException("Check-in allowed only when roster status is SCHEDULED, current: " + roster.getStatus());
        }
        if (roster.getCheckIn() != null) {
            throw new InvalidHrStateException("Staff already checked in for rosterId: " + rosterId);
        }

        roster.setCheckIn(LocalDateTime.now());
        roster.setStatus(RosterStatus.PRESENT);
        return hrMapper.toDto(rosterRepository.save(roster));
    }

    @Transactional
    public StaffRosterDto checkOut(Long rosterId) {
        Long tenantId = TenantContext.getTenantId();
        StaffRoster roster = rosterRepository.findByIdAndTenantId(rosterId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Roster entry not found: " + rosterId));

        if (roster.getCheckIn() == null) {
            throw new InvalidHrStateException("Cannot check out before check-in for rosterId: " + rosterId);
        }
        if (roster.getCheckOut() != null) {
            throw new InvalidHrStateException("Staff already checked out for rosterId: " + rosterId);
        }

        roster.setCheckOut(LocalDateTime.now());
        return hrMapper.toDto(rosterRepository.save(roster));
    }

    @Transactional(readOnly = true)
    public List<StaffRosterDto> getRosterByDate(LocalDate date) {
        return hrMapper.toRosterDtoList(
                rosterRepository.findAllByTenantIdAndRosterDate(TenantContext.getTenantId(), date));
    }

    @Transactional(readOnly = true)
    public List<StaffRosterDto> getStaffRoster(Long staffId, LocalDate fromDate, LocalDate toDate) {
        Long tenantId = TenantContext.getTenantId();
        staffProfileRepository.findByIdAndTenantId(staffId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + staffId));
        return hrMapper.toRosterDtoList(
                rosterRepository.findAllByStaffIdAndRosterDateBetween(staffId, fromDate, toDate));
    }
}
