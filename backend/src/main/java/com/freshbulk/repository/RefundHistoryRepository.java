package com.freshbulk.repository;

import com.freshbulk.entity.RefundHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RefundHistoryRepository extends JpaRepository<RefundHistory, Long> {
    List<RefundHistory> findByRefundIdOrderByCreatedAtAsc(Long refundId);
}
