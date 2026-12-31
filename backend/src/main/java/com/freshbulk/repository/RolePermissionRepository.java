package com.freshbulk.repository;

import com.freshbulk.entity.RolePermission;
import com.freshbulk.entity.RolePermissionId;
import com.freshbulk.enums.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface RolePermissionRepository extends JpaRepository<RolePermission, RolePermissionId> {

    @Query("""
            SELECT rp FROM RolePermission rp
            JOIN FETCH rp.permission
            WHERE rp.role.name IN :roleNames
            """)
    List<RolePermission> findAllByRoleNames(@Param("roleNames") Collection<RoleName> roleNames);
}
