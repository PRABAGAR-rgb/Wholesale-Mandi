package com.freshbulk.repository;

import com.freshbulk.entity.AuthSession;
import com.freshbulk.enums.AuthSessionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

    Optional<AuthSession> findBySessionIdentifier(String sessionIdentifier);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM AuthSession s JOIN FETCH s.user WHERE s.sessionIdentifier = :sessionIdentifier")
    Optional<AuthSession> findWithLockBySessionIdentifier(@Param("sessionIdentifier") String sessionIdentifier);

    @Query("SELECT s FROM AuthSession s JOIN FETCH s.user WHERE s.sessionIdentifier = :sessionIdentifier")
    Optional<AuthSession> findBySessionIdentifierWithUser(@Param("sessionIdentifier") String sessionIdentifier);

    Optional<AuthSession> findBySessionIdentifierAndUserId(String sessionIdentifier, Long userId);

    Optional<AuthSession> findByIdAndUserId(Long id, Long userId);

    List<AuthSession> findByUserIdAndStatusAndExpiresAtAfterOrderByLastActivityAtDesc(
            Long userId,
            AuthSessionStatus status,
            Instant now
    );

    @Modifying
    @Query("""
            UPDATE AuthSession s
               SET s.status = com.freshbulk.enums.AuthSessionStatus.REVOKED,
                   s.revokedAt = :now,
                   s.revocationReason = :reason
             WHERE s.user.id = :userId
               AND s.status = com.freshbulk.enums.AuthSessionStatus.ACTIVE
            """)
    int revokeAllActiveForUser(@Param("userId") Long userId, @Param("now") Instant now, @Param("reason") String reason);

    @Modifying
    @Query("""
            UPDATE AuthSession s
               SET s.lastActivityAt = :now
             WHERE s.sessionIdentifier = :sessionIdentifier
               AND s.status = com.freshbulk.enums.AuthSessionStatus.ACTIVE
            """)
    int touchLastActivity(@Param("sessionIdentifier") String sessionIdentifier, @Param("now") Instant now);
}
