package com.zaqsa.hospital.hr.service;

import com.zaqsa.hospital.hr.config.TenantContext;
import com.zaqsa.hospital.hr.dto.LeaveRequestDto;
import com.zaqsa.hospital.hr.entity.LeaveRequest;
import com.zaqsa.hospital.hr.entity.LeaveStatus;
import com.zaqsa.hospital.hr.entity.RosterStatus;
import com.zaqsa.hospital.hr.entity.StaffProfile;
import com.zaqsa.hospital.hr.entity.StaffRoster;
import com.zaqsa.hospital.hr.exception.DuplicateResourceException;
import com.zaqsa.hospital.hr.exception.InvalidHrStateException;
import com.zaqsa.hospital.hr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.hr.mapper.HrMapper;
import com.zaqsa.hospital.hr.repository.LeaveRequestRepository;
import com.zaqsa.hospital.hr.repository.StaffProfileRepository;
import com.zaqsa.hospital.hr.repository.StaffRosterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LeaveService {

    private final LeaveRequestRepository leaveRequestRepository;
    private final StaffProfileRepository staffProfileRepository;
    private final StaffRosterRepository rosterRepository;
    private final HrMapper hrMapper;

    @Transactional
    public LeaveRequestDto applyLeave(LeaveRequestDto request) {
        Long tenantId = TenantContext.getTenantId();

        StaffProfile staff = staffProfileRepository.findByIdAndTenantId(request.getStaffId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + request.getStaffId()));
        if (Boolean.FALSE.equals(staff.getIsActive())) {
            throw new InvalidHrStateException("Inactive staff cannot apply for leave: " + request.getStaffId());
        }

        if (request.getToDate().isBefore(request.getFromDate())) {
            throw new IllegalArgumentException("toDate cannot be before fromDate");
        }

        if (leaveRequestRepository.existsOverlappingLeave(request.getStaffId(), request.getFromDate(), request.getToDate())) {
            throw new DuplicateResourceException("Overlapping leave request already exists for staffId: " + request.getStaffId());
        }

        int days = (int) ChronoUnit.DAYS.between(request.getFromDate(), request.getToDate()) + 1;

        LeaveRequest entity = LeaveRequest.builder()
                .staffId(request.getStaffId())
                .leaveType(request.getLeaveType())
                .fromDate(request.getFromDate())
                .toDate(request.getToDate())
                .days(days)
                .reason(request.getReason())
                .status(LeaveStatus.PENDING)
                .build();

        LeaveRequest saved = leaveRequestRepository.save(entity);
        log.info("Leave applied id={} staffId={} days={}", saved.getId(), saved.getStaffId(), days);
        return hrMapper.toDto(saved);
    }

    @Transactional
    public LeaveRequestDto approveLeave(Long leaveId, Long approverId) {
        Long tenantId = TenantContext.getTenantId();
        LeaveRequest leave = leaveRequestRepository.findByIdAndTenantId(leaveId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found: " + leaveId));

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new InvalidHrStateException("Only PENDING leave requests can be approved, current: " + leave.getStatus());
        }

        Long effectiveApprover = approverId != null ? approverId : TenantContext.getUserId();
        leave.setStatus(LeaveStatus.APPROVED);
        leave.setApprovedBy(effectiveApprover);
        leave.setApprovedAt(LocalDateTime.now());
        LeaveRequest saved = leaveRequestRepository.save(leave);

        List<StaffRoster> rosters = rosterRepository.findAllByStaffIdAndRosterDateBetween(
                leave.getStaffId(), leave.getFromDate(), leave.getToDate());
        for (StaffRoster roster : rosters) {
            if (roster.getStatus() == RosterStatus.SCHEDULED) {
                roster.setStatus(RosterStatus.LEAVE);
                rosterRepository.save(roster);
            }
        }

        log.info("Approved leaveId={} by approverId={}", leaveId, effectiveApprover);
        return hrMapper.toDto(saved);
    }

    @Transactional
    public LeaveRequestDto rejectLeave(Long leaveId, Long approverId) {
        Long tenantId = TenantContext.getTenantId();
        LeaveRequest leave = leaveRequestRepository.findByIdAndTenantId(leaveId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave request not found: " + leaveId));

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new InvalidHrStateException("Only PENDING leave requests can be rejected, current: " + leave.getStatus());
        }

        Long effectiveApprover = approverId != null ? approverId : TenantContext.getUserId();
        leave.setStatus(LeaveStatus.REJECTED);
        leave.setApprovedBy(effectiveApprover);
        leave.setApprovedAt(LocalDateTime.now());

        LeaveRequest saved = leaveRequestRepository.save(leave);
        log.info("Rejected leaveId={} by approverId={}", leaveId, effectiveApprover);
        return hrMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestDto> listLeaveRequests(LeaveStatus status) {
        Long tenantId = TenantContext.getTenantId();
        List<LeaveRequest> list = status != null
                ? leaveRequestRepository.findAllByTenantIdAndStatus(tenantId, status)
                : leaveRequestRepository.findAllByTenantId(tenantId);
        return hrMapper.toLeaveDtoList(list);
    }

    @Transactional(readOnly = true)
    public List<LeaveRequestDto> getStaffLeaveRequests(Long staffId) {
        Long tenantId = TenantContext.getTenantId();
        staffProfileRepository.findByIdAndTenantId(staffId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff profile not found: " + staffId));
        return hrMapper.toLeaveDtoList(leaveRequestRepository.findAllByStaffIdOrderByFromDateDesc(staffId));
    }
}
