package com.zaqsa.hospital.appointment.repository;

import com.zaqsa.hospital.appointment.entity.AppointmentSlot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AppointmentSlotRepository extends JpaRepository<AppointmentSlot, Long> {

    @Query("""
            SELECT s FROM AppointmentSlot s
            WHERE s.tenantId = :tenantId
              AND s.doctorId = :doctorId
              AND s.slotDate = :slotDate
              AND s.isBlocked = false
              AND s.bookedCount < s.maxCapacity
            ORDER BY s.startTime ASC
            """)
    List<AppointmentSlot> findAvailableSlots(
            @Param("tenantId") String tenantId,
            @Param("doctorId") Long doctorId,
            @Param("slotDate") LocalDate slotDate
    );

    @Query("""
            SELECT s FROM AppointmentSlot s
            WHERE s.tenantId = :tenantId
              AND s.doctorId = :doctorId
              AND s.slotDate BETWEEN :startDate AND :endDate
            ORDER BY s.slotDate ASC, s.startTime ASC
            """)
    List<AppointmentSlot> findSlotsByDoctorAndDateRange(
            @Param("tenantId") String tenantId,
            @Param("doctorId") Long doctorId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT s FROM AppointmentSlot s
            WHERE s.id = :slotId
              AND s.tenantId = :tenantId
            """)
    Optional<AppointmentSlot> lockSlot(
            @Param("slotId") Long slotId,
            @Param("tenantId") String tenantId
    );

    Optional<AppointmentSlot> findByIdAndTenantId(Long id, String tenantId);
}
