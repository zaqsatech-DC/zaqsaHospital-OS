package com.zaqsa.hospital.hr.service;

import com.zaqsa.hospital.hr.config.TenantContext;
import com.zaqsa.hospital.hr.dto.AttendanceLogDto;
import com.zaqsa.hospital.hr.dto.BiometricPunchRequest;
import com.zaqsa.hospital.hr.dto.EmployeeAttendanceSummaryDto;
import com.zaqsa.hospital.hr.dto.EnrollBiometricRequest;
import com.zaqsa.hospital.hr.dto.StaffBiometricDto;
import com.zaqsa.hospital.hr.entity.AttendanceLog;
import com.zaqsa.hospital.hr.entity.BiometricFinger;
import com.zaqsa.hospital.hr.entity.PunchType;
import com.zaqsa.hospital.hr.entity.RosterStatus;
import com.zaqsa.hospital.hr.entity.StaffBiometric;
import com.zaqsa.hospital.hr.entity.StaffProfile;
import com.zaqsa.hospital.hr.entity.StaffRoster;
import com.zaqsa.hospital.hr.entity.VerificationMethod;
import com.zaqsa.hospital.hr.exception.DuplicateResourceException;
import com.zaqsa.hospital.hr.exception.InvalidHrStateException;
import com.zaqsa.hospital.hr.exception.ResourceNotFoundException;
import com.zaqsa.hospital.hr.repository.AttendanceLogRepository;
import com.zaqsa.hospital.hr.repository.StaffBiometricRepository;
import com.zaqsa.hospital.hr.repository.StaffProfileRepository;
import com.zaqsa.hospital.hr.repository.StaffRosterRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final StaffProfileRepository staffProfileRepository;
    private final StaffBiometricRepository biometricRepository;
    private final AttendanceLogRepository attendanceLogRepository;
    private final StaffRosterRepository staffRosterRepository;

    @Value("${hr.attendance.zone:Asia/Kolkata}")
    private String attendanceZone;

    private ZoneId resolveZone() {
        return ZoneId.of(attendanceZone);
    }

    @Transactional
    public StaffBiometricDto enrollFingerprint(EnrollBiometricRequest request) {
        Long tenantId = TenantContext.getTenantId();
        StaffProfile staff = staffProfileRepository.findByIdAndTenantId(request.getStaffId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found with id: " + request.getStaffId()));

        if (!Boolean.TRUE.equals(staff.getIsActive())) {
            throw new InvalidHrStateException("Cannot enroll fingerprint for inactive employee: " + staff.getEmployeeCode());
        }

        BiometricFinger finger = request.getFingerIndex() != null ? request.getFingerIndex() : BiometricFinger.RIGHT_INDEX;
        String token = StringUtils.hasText(request.getBiometricToken())
                ? request.getBiometricToken().trim()
                : buildBiometricToken(staff.getEmployeeCode(), finger);

        biometricRepository.findByTenantIdAndBiometricTokenAndIsActiveTrue(tenantId, token)
                .ifPresent(existing -> {
                    if (!existing.getStaffId().equals(staff.getId())) {
                        throw new DuplicateResourceException("Biometric token already assigned to another employee");
                    }
                });

        String rawTemplate = StringUtils.hasText(request.getSampleTemplate())
                ? request.getSampleTemplate().trim()
                : token + ":" + UUID.randomUUID();
        String templateHash = sha256Hex(rawTemplate);
        String deviceId = StringUtils.hasText(request.getDeviceId()) ? request.getDeviceId().trim() : "KIOSK-MAIN-01";

        Optional<StaffBiometric> existingByFinger = biometricRepository.findByStaffIdAndFingerIndex(staff.getId(), finger);
        StaffBiometric entity;
        if (existingByFinger.isPresent()) {
            entity = existingByFinger.get();
            if (Boolean.TRUE.equals(entity.getIsActive())) {
                throw new DuplicateResourceException(
                        "Fingerprint already enrolled for " + staff.getEmployeeCode() + " (" + finger + ")");
            }
            entity.setBiometricToken(token);
            entity.setTemplateHash(templateHash);
            entity.setDeviceId(deviceId);
            entity.setEnrolledBy(TenantContext.getUserId());
            entity.setEnrolledAt(Instant.now());
            entity.setIsActive(true);
        } else {
            entity = StaffBiometric.builder()
                    .tenantId(tenantId)
                    .staffId(staff.getId())
                    .fingerIndex(finger)
                    .biometricToken(token)
                    .templateHash(templateHash)
                    .deviceId(deviceId)
                    .enrolledBy(TenantContext.getUserId())
                    .enrolledAt(Instant.now())
                    .isActive(true)
                    .build();
        }

        StaffBiometric saved = biometricRepository.save(entity);
        log.info("Enrolled biometric {} ({}) for staff {}", saved.getBiometricToken(), finger, staff.getEmployeeCode());
        return toBiometricDto(saved, staff);
    }

    @Transactional(readOnly = true)
    public List<StaffBiometricDto> listEnrolledTemplates(Long staffId) {
        Long tenantId = TenantContext.getTenantId();
        Map<Long, StaffProfile> staffById = staffProfileRepository.findAllByTenantId(tenantId).stream()
                .collect(Collectors.toMap(StaffProfile::getId, Function.identity()));

        List<StaffBiometric> templates = staffId != null
                ? biometricRepository.findAllByTenantIdAndStaffIdAndIsActiveTrueOrderByIdAsc(tenantId, staffId)
                : biometricRepository.findAllByTenantIdAndIsActiveTrueOrderByStaffIdAscIdAsc(tenantId);

        return templates.stream()
                .map(t -> toBiometricDto(t, staffById.get(t.getStaffId())))
                .toList();
    }

    @Transactional
    public void deactivateTemplate(Long templateId) {
        Long tenantId = TenantContext.getTenantId();
        StaffBiometric biometric = biometricRepository.findByIdAndTenantId(templateId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Biometric template not found with id: " + templateId));
        biometric.setIsActive(false);
        biometricRepository.save(biometric);
    }

    @Transactional
    public AttendanceLogDto recordFingerprintPunch(BiometricPunchRequest request) {
        Long tenantId = TenantContext.getTenantId();
        Instant punchedAt = Instant.now();
        ZoneId zone = resolveZone();
        LocalDate attendanceDate = ZonedDateTime.ofInstant(punchedAt, zone).toLocalDate();

        StaffBiometric matchedBiometric;
        StaffProfile staff;

        if (StringUtils.hasText(request.getBiometricToken())) {
            String token = request.getBiometricToken().trim();
            matchedBiometric = biometricRepository.findByTenantIdAndBiometricTokenAndIsActiveTrue(tenantId, token)
                    .orElseThrow(() -> new ResourceNotFoundException("Unrecognized or inactive fingerprint token: " + token));
            staff = staffProfileRepository.findByIdAndTenantId(matchedBiometric.getStaffId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Staff not found for biometric token"));
            if (request.getStaffId() != null && !request.getStaffId().equals(staff.getId())) {
                throw new InvalidHrStateException("Fingerprint token does not match selected employee");
            }
            if (StringUtils.hasText(request.getEmployeeCode())
                    && !request.getEmployeeCode().trim().equalsIgnoreCase(staff.getEmployeeCode())) {
                throw new InvalidHrStateException("Fingerprint token does not match employee code " + request.getEmployeeCode());
            }
        } else {
            staff = resolveStaff(request, tenantId);
            List<StaffBiometric> enrolled = biometricRepository
                    .findAllByTenantIdAndStaffIdAndIsActiveTrueOrderByIdAsc(tenantId, staff.getId());
            if (enrolled.isEmpty()) {
                throw new InvalidHrStateException(
                        "No active fingerprint enrolled for " + staff.getEmployeeCode() + ". Please enroll fingerprint first.");
            }
            if (request.getFingerIndex() != null) {
                matchedBiometric = enrolled.stream()
                        .filter(b -> b.getFingerIndex() == request.getFingerIndex())
                        .findFirst()
                        .orElseThrow(() -> new InvalidHrStateException(
                                "Finger " + request.getFingerIndex() + " is not enrolled for " + staff.getEmployeeCode()));
            } else {
                matchedBiometric = enrolled.get(0);
            }
        }

        if (!Boolean.TRUE.equals(staff.getIsActive())) {
            throw new InvalidHrStateException("Inactive employee cannot record attendance: " + staff.getEmployeeCode());
        }

        PunchType punchType = request.getPunchType() != null
                ? request.getPunchType()
                : inferNextPunchType(tenantId, staff.getId(), attendanceDate);

        VerificationMethod method = request.getVerificationMethod() != null
                ? request.getVerificationMethod()
                : VerificationMethod.FINGERPRINT_SCANNER;
        String deviceId = StringUtils.hasText(request.getDeviceId())
                ? request.getDeviceId().trim()
                : matchedBiometric.getDeviceId();
        BigDecimal matchScore = request.getMatchScore() != null
                ? request.getMatchScore()
                : new BigDecimal("99.40");

        AttendanceLog logEntry = AttendanceLog.builder()
                .tenantId(tenantId)
                .staffId(staff.getId())
                .biometricId(matchedBiometric.getId())
                .employeeCode(staff.getEmployeeCode())
                .attendanceDate(attendanceDate)
                .punchType(punchType)
                .punchedAt(punchedAt)
                .verificationMethod(method)
                .fingerIndex(matchedBiometric.getFingerIndex().name())
                .deviceId(deviceId)
                .matchScore(matchScore)
                .remarks(StringUtils.hasText(request.getRemarks()) ? request.getRemarks().trim() : null)
                .build();

        AttendanceLog saved = attendanceLogRepository.save(logEntry);
        syncRosterIfPresent(staff.getId(), attendanceDate, punchType, punchedAt, zone);

        log.info("Recorded biometric {} for {} at {}", punchType, staff.getEmployeeCode(), punchedAt);
        return toAttendanceDto(saved, staff);
    }

    @Transactional(readOnly = true)
    public List<AttendanceLogDto> getDailyLogs(LocalDate date, Long staffId) {
        Long tenantId = TenantContext.getTenantId();
        LocalDate targetDate = date != null ? date : ZonedDateTime.now(resolveZone()).toLocalDate();
        Map<Long, StaffProfile> staffById = staffProfileRepository.findAllByTenantId(tenantId).stream()
                .collect(Collectors.toMap(StaffProfile::getId, Function.identity()));

        List<AttendanceLog> logs = staffId != null
                ? attendanceLogRepository.findAllByTenantIdAndStaffIdAndAttendanceDateOrderByPunchedAtAsc(tenantId, staffId, targetDate)
                        .stream().sorted(Comparator.comparing(AttendanceLog::getPunchedAt).reversed()).toList()
                : attendanceLogRepository.findAllByTenantIdAndAttendanceDateOrderByPunchedAtDesc(tenantId, targetDate);

        return logs.stream()
                .map(entry -> toAttendanceDto(entry, staffById.get(entry.getStaffId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmployeeAttendanceSummaryDto> getDailySummaryForAllEmployees(LocalDate date) {
        Long tenantId = TenantContext.getTenantId();
        ZoneId zone = resolveZone();
        LocalDate today = ZonedDateTime.now(zone).toLocalDate();
        LocalDate targetDate = date != null ? date : today;

        List<StaffProfile> activeStaff = staffProfileRepository.findAllByTenantIdAndIsActiveTrue(tenantId);
        List<StaffBiometric> allBiometrics = biometricRepository.findAllByTenantIdAndIsActiveTrueOrderByStaffIdAscIdAsc(tenantId);
        List<AttendanceLog> dayLogs = attendanceLogRepository
                .findAllByTenantIdAndAttendanceDateOrderByPunchedAtDesc(tenantId, targetDate);

        Map<Long, List<StaffBiometric>> bioByStaff = allBiometrics.stream()
                .collect(Collectors.groupingBy(StaffBiometric::getStaffId));

        Map<Long, List<AttendanceLog>> logsByStaff = dayLogs.stream()
                .collect(Collectors.groupingBy(AttendanceLog::getStaffId));

        Instant now = Instant.now();
        return activeStaff.stream()
                .sorted(Comparator.comparing(StaffProfile::getEmployeeCode))
                .map(staff -> buildEmployeeSummary(
                        staff,
                        bioByStaff.getOrDefault(staff.getId(), List.of()),
                        logsByStaff.getOrDefault(staff.getId(), List.of()),
                        targetDate.equals(today),
                        now))
                .toList();
    }

    private StaffProfile resolveStaff(BiometricPunchRequest request, Long tenantId) {
        if (request.getStaffId() != null) {
            return staffProfileRepository.findByIdAndTenantId(request.getStaffId(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Staff not found with id: " + request.getStaffId()));
        }
        if (StringUtils.hasText(request.getEmployeeCode())) {
            return staffProfileRepository.findByEmployeeCodeAndTenantId(request.getEmployeeCode().trim().toUpperCase(), tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("Staff not found with code: " + request.getEmployeeCode()));
        }
        Long currentUserId = TenantContext.getUserId();
        if (currentUserId != null) {
            return staffProfileRepository.findByUserIdAndTenantId(currentUserId, tenantId)
                    .orElseThrow(() -> new ResourceNotFoundException("No staff profile linked to current user"));
        }
        throw new IllegalArgumentException("Provide biometricToken, staffId, or employeeCode");
    }

    private PunchType inferNextPunchType(Long tenantId, Long staffId, LocalDate date) {
        return attendanceLogRepository
                .findTopByTenantIdAndStaffIdAndAttendanceDateOrderByPunchedAtDesc(tenantId, staffId, date)
                .map(last -> switch (last.getPunchType()) {
                    case CHECK_IN, BREAK_IN -> PunchType.CHECK_OUT;
                    case BREAK_OUT -> PunchType.BREAK_IN;
                    case CHECK_OUT -> PunchType.CHECK_IN;
                })
                .orElse(PunchType.CHECK_IN);
    }

    private void syncRosterIfPresent(Long staffId, LocalDate date, PunchType punchType, Instant punchedAt, ZoneId zone) {
        staffRosterRepository.findByStaffIdAndRosterDate(staffId, date).ifPresent(roster -> {
            ZonedDateTime localTime = ZonedDateTime.ofInstant(punchedAt, zone);
            if (punchType == PunchType.CHECK_IN) {
                roster.setStatus(RosterStatus.PRESENT);
                if (roster.getCheckIn() == null) {
                    roster.setCheckIn(localTime.toLocalDateTime());
                }
            } else if (punchType == PunchType.CHECK_OUT) {
                roster.setCheckOut(localTime.toLocalDateTime());
            }
            staffRosterRepository.save(roster);
        });
    }

    private EmployeeAttendanceSummaryDto buildEmployeeSummary(
            StaffProfile staff,
            List<StaffBiometric> biometrics,
            List<AttendanceLog> logsDesc,
            boolean isToday,
            Instant now) {

        List<AttendanceLog> asc = logsDesc.stream()
                .sorted(Comparator.comparing(AttendanceLog::getPunchedAt))
                .toList();

        Instant firstIn = asc.stream()
                .filter(l -> l.getPunchType() == PunchType.CHECK_IN)
                .map(AttendanceLog::getPunchedAt)
                .findFirst()
                .orElse(null);

        Instant lastOut = asc.stream()
                .filter(l -> l.getPunchType() == PunchType.CHECK_OUT)
                .map(AttendanceLog::getPunchedAt)
                .reduce((first, second) -> second)
                .orElse(null);

        AttendanceLog latest = asc.isEmpty() ? null : asc.get(asc.size() - 1);
        String status = latest == null ? "NOT_PUNCHED" : switch (latest.getPunchType()) {
            case CHECK_IN, BREAK_IN -> "PRESENT";
            case BREAK_OUT -> "ON_BREAK";
            case CHECK_OUT -> "CHECKED_OUT";
        };

        long workedMinutes = calculateWorkedMinutes(asc, isToday, now);

        return EmployeeAttendanceSummaryDto.builder()
                .staffId(staff.getId())
                .userId(staff.getUserId())
                .employeeCode(staff.getEmployeeCode())
                .designation(staff.getDesignation())
                .departmentId(staff.getDepartmentId())
                .employmentType(staff.getEmploymentType())
                .fingerprintEnrolled(!biometrics.isEmpty())
                .enrolledFingers(biometrics.stream().map(b -> b.getFingerIndex().name()).toList())
                .primaryBiometricToken(biometrics.isEmpty() ? null : biometrics.get(0).getBiometricToken())
                .attendanceStatus(status)
                .firstCheckIn(firstIn)
                .lastCheckOut(lastOut)
                .lastPunchAt(latest != null ? latest.getPunchedAt() : null)
                .lastPunchType(latest != null ? latest.getPunchType() : null)
                .totalPunches(asc.size())
                .workedMinutes(workedMinutes)
                .build();
    }

    private long calculateWorkedMinutes(List<AttendanceLog> asc, boolean isToday, Instant now) {
        Instant activeStart = null;
        long totalMinutes = 0;
        for (AttendanceLog logEntry : asc) {
            if (logEntry.getPunchType() == PunchType.CHECK_IN || logEntry.getPunchType() == PunchType.BREAK_IN) {
                if (activeStart == null) {
                    activeStart = logEntry.getPunchedAt();
                }
            } else if ((logEntry.getPunchType() == PunchType.CHECK_OUT || logEntry.getPunchType() == PunchType.BREAK_OUT)
                    && activeStart != null) {
                totalMinutes += Math.max(0, Duration.between(activeStart, logEntry.getPunchedAt()).toMinutes());
                activeStart = null;
            }
        }
        if (activeStart != null && isToday) {
            totalMinutes += Math.max(0, Duration.between(activeStart, now).toMinutes());
        }
        return totalMinutes;
    }

    private StaffBiometricDto toBiometricDto(StaffBiometric b, StaffProfile staff) {
        return StaffBiometricDto.builder()
                .id(b.getId())
                .staffId(b.getStaffId())
                .employeeCode(staff != null ? staff.getEmployeeCode() : null)
                .designation(staff != null ? staff.getDesignation() : null)
                .fingerIndex(b.getFingerIndex())
                .biometricToken(b.getBiometricToken())
                .deviceId(b.getDeviceId())
                .enrolledAt(b.getEnrolledAt())
                .isActive(b.getIsActive())
                .build();
    }

    private AttendanceLogDto toAttendanceDto(AttendanceLog entry, StaffProfile staff) {
        return AttendanceLogDto.builder()
                .id(entry.getId())
                .uuid(entry.getUuid())
                .staffId(entry.getStaffId())
                .biometricId(entry.getBiometricId())
                .employeeCode(entry.getEmployeeCode())
                .designation(staff != null ? staff.getDesignation() : null)
                .attendanceDate(entry.getAttendanceDate())
                .punchType(entry.getPunchType())
                .punchedAt(entry.getPunchedAt())
                .verificationMethod(entry.getVerificationMethod())
                .fingerIndex(entry.getFingerIndex())
                .deviceId(entry.getDeviceId())
                .matchScore(entry.getMatchScore())
                .remarks(entry.getRemarks())
                .build();
    }

    private String buildBiometricToken(String employeeCode, BiometricFinger finger) {
        String code = employeeCode.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        String suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        return "FP-" + code + "-" + finger.name() + "-" + suffix;
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
