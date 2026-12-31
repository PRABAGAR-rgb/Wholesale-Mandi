package com.freshbulk.repository;

import com.freshbulk.entity.EmailVerificationToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    Optional<EmailVerificationToken> findByTokenHash(String tokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM EmailVerificationToken t WHERE t.user.id = :userId AND t.verifiedAt IS NULL AND t.invalidatedAt IS NULL ORDER BY t.createdAt DESC LIMIT 1")
    Optional<EmailVerificationToken> findLatestActiveWithLockByUserId(@Param("userId") Long userId);

    Optional<EmailVerificationToken> findTopByUserIdOrderByCreatedAtDesc(Long userId);

    @Modifying
    @Query("UPDATE EmailVerificationToken t SET t.invalidatedAt = :now WHERE t.user.id = :userId AND t.verifiedAt IS NULL AND t.invalidatedAt IS NULL")
    int invalidateAllActiveForUser(@Param("userId") Long userId, @Param("now") Instant now);
}
