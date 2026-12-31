package com.freshbulk.repository;

import com.freshbulk.entity.ProductApproval;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductApprovalRepository extends JpaRepository<ProductApproval, Long> {

    List<ProductApproval> findByProductIdOrderByCreatedAtDesc(Long productId);
}
