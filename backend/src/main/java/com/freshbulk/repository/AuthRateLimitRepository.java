package com.freshbulk.repository;

import com.freshbulk.entity.AuthRateLimit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AuthRateLimitRepository extends JpaRepository<AuthRateLimit, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM AuthRateLimit a WHERE a.rateKey = :rateKey")
    Optional<AuthRateLimit> findWithLockByRateKey(@Param("rateKey") String rateKey);
}
