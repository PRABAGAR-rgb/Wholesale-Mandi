package com.freshbulk.repository;

import com.freshbulk.entity.UserRole;
import com.freshbulk.entity.UserRoleId;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserRoleRepository extends JpaRepository<UserRole, UserRoleId> {

    List<UserRole> findByUserId(Long userId);

    boolean existsByUserIdAndRoleName(Long userId, RoleName roleName);

    boolean existsByRoleName(RoleName roleName);

    long countByRoleName(RoleName roleName);

    long countByRoleNameAndUserAccountStatus(RoleName roleName, AccountStatus status);

    @Query("SELECT ur FROM UserRole ur JOIN FETCH ur.role WHERE ur.user.id = :userId")
    List<UserRole> findByUserIdWithRole(@Param("userId") Long userId);

    @Query(
            value = "SELECT ur FROM UserRole ur JOIN FETCH ur.user u WHERE ur.role.name = :roleName",
            countQuery = "SELECT COUNT(ur) FROM UserRole ur WHERE ur.role.name = :roleName"
    )
    Page<UserRole> findByRoleNameWithUser(@Param("roleName") RoleName roleName, Pageable pageable);

    @Query("SELECT DISTINCT ur.user FROM UserRole ur WHERE ur.role.name IN :roleNames AND ur.user.accountStatus = 'ACTIVE'")
    List<com.freshbulk.entity.User> findActiveUsersByRoleNames(@Param("roleNames") List<RoleName> roleNames);
}
