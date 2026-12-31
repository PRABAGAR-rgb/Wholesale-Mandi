package com.freshbulk.repository;

import com.freshbulk.entity.User;
import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query("""
            SELECT DISTINCT u FROM User u
            JOIN u.userRoles ur
            JOIN ur.role r
            WHERE u.accountStatus = 'ACTIVE'
              AND r.name IN :roleNames
            """)
    List<User> findActiveUsersByRoleNames(@Param("roleNames") Collection<RoleName> roleNames);

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    List<User> findByAccountStatus(AccountStatus accountStatus);

    Page<User> findByAccountStatus(AccountStatus accountStatus, Pageable pageable);

    long countByAccountStatus(AccountStatus accountStatus);

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE u.id = :id")
    Optional<User> findByIdWithRoles(@Param("id") Long id);

    @Query("SELECT DISTINCT u FROM User u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE u.email = :email")
    Optional<User> findByEmailWithRoles(@Param("email") String email);

    @Query("""
            SELECT DISTINCT u FROM User u
            LEFT JOIN u.userRoles ur
            LEFT JOIN ur.role r
            WHERE (:status IS NULL OR u.accountStatus = :status)
              AND (:roleName IS NULL OR r.name = :roleName)
              AND (:search IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(u.email) LIKE LOWER(CONCAT('%', :search, '%')))
            """)
    Page<User> searchUsers(
            @Param("search") String search,
            @Param("status") AccountStatus status,
            @Param("roleName") RoleName roleName,
            Pageable pageable
    );
}
