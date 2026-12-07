package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.LeaveRequest;
import com.zaqsa.hospital.hr.entity.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    @Query("""
            SELECT l FROM LeaveRequest l
            JOIN StaffProfile s ON l.staffId = s.id
            WHERE l.id = :id AND s.tenantId = :tenantId
            """)
    Optional<LeaveRequest> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);

    @Query("""
            SELECT l FROM LeaveRequest l
            JOIN StaffProfile s ON l.staffId = s.id
            WHERE s.tenantId = :tenantId
            ORDER BY l.fromDate DESC
            """)
    List<LeaveRequest> findAllByTenantId(@Param("tenantId") Long tenantId);

    List<LeaveRequest> findAllByStaffIdOrderByFromDateDesc(Long staffId);

    @Query("""
            SELECT l FROM LeaveRequest l
            JOIN StaffProfile s ON l.staffId = s.id
            WHERE s.tenantId = :tenantId AND l.status = :status
            ORDER BY l.fromDate ASC
            """)
    List<LeaveRequest> findAllByTenantIdAndStatus(@Param("tenantId") Long tenantId,
                                                  @Param("status") LeaveStatus status);

    @Query("""
            SELECT COUNT(l) > 0 FROM LeaveRequest l
            WHERE l.staffId = :staffId
              AND l.status IN ('PENDING', 'APPROVED')
              AND l.fromDate <= :toDate
              AND l.toDate >= :fromDate
            """)
    boolean existsOverlappingLeave(@Param("staffId") Long staffId,
                                   @Param("fromDate") LocalDate fromDate,
                                   @Param("toDate") LocalDate toDate);
}
