package com.freshbulk.repository;

import com.freshbulk.entity.Review;
import com.freshbulk.enums.ReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    Page<Review> findByProductIdAndReviewStatusOrderByCreatedAtDesc(
            Long productId,
            ReviewStatus reviewStatus,
            Pageable pageable
    );

    boolean existsByOrderItemId(Long orderItemId);
}
