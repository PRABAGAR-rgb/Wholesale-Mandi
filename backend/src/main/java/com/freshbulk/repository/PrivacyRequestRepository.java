package com.freshbulk.repository;

import com.freshbulk.entity.PrivacyRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrivacyRequestRepository extends JpaRepository<PrivacyRequest, Long> {
    @EntityGraph(attributePaths = {"user"})
    List<PrivacyRequest> findByUserIdOrderByCreatedAtDesc(Long userId);

    @EntityGraph(attributePaths = {"user"})
    List<PrivacyRequest> findTop100ByOrderByCreatedAtDesc();
}
