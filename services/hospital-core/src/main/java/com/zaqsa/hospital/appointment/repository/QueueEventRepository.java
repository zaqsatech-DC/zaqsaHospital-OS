package com.zaqsa.hospital.appointment.repository;

import com.zaqsa.hospital.appointment.entity.QueueEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QueueEventRepository extends JpaRepository<QueueEvent, Long> {
    List<QueueEvent> findByTenantIdAndTokenIdOrderByAtAsc(String tenantId, Long tokenId);

    @Modifying
    @Query("DELETE FROM QueueEvent e WHERE e.tenantId = :tenantId AND e.tokenId IN :tokenIds")
    void deleteByTenantIdAndTokenIdIn(@Param("tenantId") String tenantId, @Param("tokenIds") List<Long> tokenIds);
}
