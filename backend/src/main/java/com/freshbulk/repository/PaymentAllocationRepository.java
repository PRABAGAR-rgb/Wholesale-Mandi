package com.freshbulk.repository;

import com.freshbulk.entity.PaymentAllocation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentAllocationRepository extends JpaRepository<PaymentAllocation, Long> {

    @EntityGraph(attributePaths = {"order", "purchaseOrder", "goodsReceipt"})
    List<PaymentAllocation> findByBusinessPaymentIdOrderByIdAsc(Long businessPaymentId);

    @Query("""
            SELECT COALESCE(SUM(pa.allocatedAmount), 0)
            FROM PaymentAllocation pa
            WHERE pa.order.id = :orderId
              AND pa.businessPayment.verificationStatus = 'CONFIRMED'
            """)
    BigDecimal sumConfirmedAllocatedForOrder(@Param("orderId") Long orderId);

    @Query("""
            SELECT COALESCE(SUM(pa.allocatedAmount), 0)
            FROM PaymentAllocation pa
            WHERE pa.purchaseOrder.id = :poId
              AND pa.businessPayment.verificationStatus = 'CONFIRMED'
            """)
    BigDecimal sumConfirmedAllocatedForPurchaseOrder(@Param("poId") Long poId);
}
