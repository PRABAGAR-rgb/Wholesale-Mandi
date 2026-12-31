package com.freshbulk.repository;

import com.freshbulk.entity.PasswordResetToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordResetToken t WHERE t.resetTokenHash = :resetHash")
    Optional<PasswordResetToken> findWithLockByResetTokenHash(@Param("resetHash") String resetHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordResetToken t WHERE t.tokenHash = :tokenHash")
    Optional<PasswordResetToken> findWithLockByTokenHash(@Param("tokenHash") String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM PasswordResetToken t WHERE t.user.id = :userId AND t.purpose = :purpose AND t.usedAt IS NULL AND t.invalidatedAt IS NULL ORDER BY t.createdAt DESC LIMIT 1")
    Optional<PasswordResetToken> findLatestActiveWithLockByUserIdAndPurpose(
            @Param("userId") Long userId,
            @Param("purpose") String purpose
    );

    Optional<PasswordResetToken> findTopByUserIdAndPurposeOrderByCreatedAtDesc(Long userId, String purpose);

    @Modifying
    @Query("UPDATE PasswordResetToken t SET t.invalidatedAt = :now WHERE t.user.id = :userId AND t.usedAt IS NULL AND t.invalidatedAt IS NULL")
    int invalidateAllActiveForUser(@Param("userId") Long userId, @Param("now") Instant now);
}
