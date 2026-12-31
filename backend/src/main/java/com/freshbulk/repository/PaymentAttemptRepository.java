package com.freshbulk.repository;

import com.freshbulk.entity.PaymentAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {
    List<PaymentAttempt> findByOrderIdOrderByCreatedAtDesc(Long orderId);
    List<PaymentAttempt> findByPaymentIdOrderByCreatedAtDesc(Long paymentId);
    Optional<PaymentAttempt> findTopByOrderIdOrderByAttemptNumberDesc(Long orderId);
    Optional<PaymentAttempt> findByProviderOrderId(String providerOrderId);
}
