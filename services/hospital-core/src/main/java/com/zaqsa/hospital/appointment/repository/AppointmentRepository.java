package com.zaqsa.hospital.appointment.repository;

import com.zaqsa.hospital.appointment.entity.Appointment;
import com.zaqsa.hospital.appointment.entity.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Optional<Appointment> findByIdAndTenantId(Long id, String tenantId);

    Optional<Appointment> findByAppointmentNumberAndTenantId(String appointmentNumber, String tenantId);

    List<Appointment> findByTenantIdAndDoctorIdAndAppointmentDateOrderByCreatedAtAsc(
            String tenantId, Long doctorId, LocalDate appointmentDate
    );

    @Query("""
            SELECT a FROM Appointment a
            WHERE a.tenantId = :tenantId
              AND a.departmentId = :departmentId
              AND a.appointmentDate = :date
              AND a.status IN :statuses
            ORDER BY a.isUrgent DESC, a.tokenNumber ASC, a.createdAt ASC
            """)
    List<Appointment> findDepartmentQueue(
            @Param("tenantId") String tenantId,
            @Param("departmentId") Long departmentId,
            @Param("date") LocalDate date,
            @Param("statuses") List<AppointmentStatus> statuses
    );

    @Query("""
            SELECT COALESCE(MAX(a.tokenNumber), 0) FROM Appointment a
            WHERE a.tenantId = :tenantId
              AND a.departmentId = :departmentId
              AND a.appointmentDate = :date
            """)
    Integer findMaxTokenNumberForDepartmentAndDate(
            @Param("tenantId") String tenantId,
            @Param("departmentId") Long departmentId,
            @Param("date") LocalDate date
    );

    List<Appointment> findByTenantIdAndPatientIdOrderByAppointmentDateDesc(String tenantId, Long patientId);
}
