package com.freshbulk.repository;

import com.freshbulk.entity.Cart;
import com.freshbulk.enums.CartStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUserIdAndCartStatus(Long userId, CartStatus cartStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Cart c WHERE c.user.id = :userId AND c.cartStatus = :status")
    Optional<Cart> findByUserIdAndCartStatusForUpdate(
            @Param("userId") Long userId,
            @Param("status") CartStatus status
    );
}
