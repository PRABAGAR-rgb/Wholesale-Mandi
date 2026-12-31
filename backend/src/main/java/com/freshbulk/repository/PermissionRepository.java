package com.freshbulk.repository;

import com.freshbulk.entity.Permission;
import com.freshbulk.enums.PermissionName;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PermissionRepository extends JpaRepository<Permission, Long> {

    Optional<Permission> findByName(PermissionName name);
}
