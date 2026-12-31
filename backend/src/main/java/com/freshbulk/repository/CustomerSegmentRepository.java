package com.freshbulk.repository;

import com.freshbulk.entity.CustomerSegment;
import com.freshbulk.enums.CustomerSegmentRfm;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CustomerSegmentRepository extends JpaRepository<CustomerSegment, Long> {
    Optional<CustomerSegment> findByCustomerId(Long customerId);
    List<CustomerSegment> findBySegmentCodeOrderByMonetarySpendDesc(CustomerSegmentRfm segmentCode);
    List<CustomerSegment> findAllByOrderByRfmCompositeScoreDesc();
}
