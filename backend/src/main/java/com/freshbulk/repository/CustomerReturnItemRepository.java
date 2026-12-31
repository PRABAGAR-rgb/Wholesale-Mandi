package com.freshbulk.repository;

import com.freshbulk.entity.CustomerReturnItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface CustomerReturnItemRepository extends JpaRepository<CustomerReturnItem, Long> {

    @EntityGraph(attributePaths = {"orderItem", "product", "restoredBatch"})
    List<CustomerReturnItem> findByCustomerReturnIdOrderByIdAsc(Long customerReturnId);

    @Query("""
            SELECT COALESCE(SUM(cri.returnedQuantity), 0)
            FROM CustomerReturnItem cri
            WHERE cri.orderItem.id = :orderItemId
              AND cri.customerReturn.status NOT IN ('REJECTED', 'CANCELLED')
            """)
    BigDecimal sumSubmittedReturnQuantityForOrderItem(@Param("orderItemId") Long orderItemId);
}
