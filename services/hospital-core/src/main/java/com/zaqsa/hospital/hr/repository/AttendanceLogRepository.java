package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.AttendanceLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendanceLogRepository extends JpaRepository<AttendanceLog, Long> {

    List<AttendanceLog> findAllByTenantIdAndAttendanceDateOrderByPunchedAtDesc(Long tenantId, LocalDate attendanceDate);

    List<AttendanceLog> findAllByTenantIdAndStaffIdAndAttendanceDateOrderByPunchedAtAsc(
            Long tenantId, Long staffId, LocalDate attendanceDate);

    Optional<AttendanceLog> findTopByTenantIdAndStaffIdAndAttendanceDateOrderByPunchedAtDesc(
            Long tenantId, Long staffId, LocalDate attendanceDate);
}
