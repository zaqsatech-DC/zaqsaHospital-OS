package com.zaqsa.hospital.appointment.repository;

import com.zaqsa.hospital.appointment.entity.DoctorOpdTiming;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DoctorOpdTimingRepository extends JpaRepository<DoctorOpdTiming, Long> {

    List<DoctorOpdTiming> findByTenantIdAndDoctorIdOrderByWeekdayAscStartTimeAsc(String tenantId, Long doctorId);

    List<DoctorOpdTiming> findByTenantIdAndDoctorIdAndWeekdayAndActiveTrueOrderByStartTimeAsc(
            String tenantId, Long doctorId, Integer weekday);

    List<DoctorOpdTiming> findByTenantIdAndDoctorIdAndActiveTrueOrderByWeekdayAscStartTimeAsc(
            String tenantId, Long doctorId);
}
