package com.zaqsa.hospital.auth.repository;

import com.zaqsa.hospital.auth.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByTenantIdAndUsernameAndDeletedAtIsNull(Long tenantId, String username);

    Optional<User> findByIdAndDeletedAtIsNull(Long id);

    Optional<User> findByUuidAndDeletedAtIsNull(String uuid);

    boolean existsByTenantIdAndUsernameAndDeletedAtIsNull(Long tenantId, String username);

    boolean existsByTenantIdAndEmailAndDeletedAtIsNull(Long tenantId, String email);

    Page<User> findAllByTenantIdAndDeletedAtIsNull(Long tenantId, Pageable pageable);

    long countByTenantIdAndDeletedAtIsNull(Long tenantId);
}
