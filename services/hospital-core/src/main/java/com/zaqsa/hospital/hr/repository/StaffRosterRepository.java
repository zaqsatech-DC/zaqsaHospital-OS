package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.StaffRoster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface StaffRosterRepository extends JpaRepository<StaffRoster, Long> {

    Optional<StaffRoster> findByStaffIdAndRosterDate(Long staffId, LocalDate rosterDate);

    List<StaffRoster> findAllByStaffIdAndRosterDateBetween(Long staffId, LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT r FROM StaffRoster r
            JOIN StaffProfile s ON r.staffId = s.id
            WHERE s.tenantId = :tenantId AND r.rosterDate = :rosterDate
            """)
    List<StaffRoster> findAllByTenantIdAndRosterDate(@Param("tenantId") Long tenantId,
                                                     @Param("rosterDate") LocalDate rosterDate);

    @Query("""
            SELECT r FROM StaffRoster r
            JOIN StaffProfile s ON r.staffId = s.id
            WHERE r.id = :id AND s.tenantId = :tenantId
            """)
    Optional<StaffRoster> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
