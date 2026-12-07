package com.zaqsa.hospital.auth.repository;

import com.zaqsa.hospital.auth.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByTenantIdAndSlug(Long tenantId, String slug);

    Set<Role> findByTenantIdAndSlugIn(Long tenantId, Set<String> slugs);

    List<Role> findAllByTenantId(Long tenantId);
}
