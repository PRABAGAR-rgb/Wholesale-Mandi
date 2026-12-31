package com.freshbulk.repository;

import com.freshbulk.entity.OrderIdempotencyKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderIdempotencyKeyRepository extends JpaRepository<OrderIdempotencyKey, Long> {

    Optional<OrderIdempotencyKey> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
