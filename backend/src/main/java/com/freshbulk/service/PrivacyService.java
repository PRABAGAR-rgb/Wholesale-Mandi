package com.freshbulk.service;

import com.freshbulk.entity.PrivacyRequest;
import com.freshbulk.entity.User;
import com.freshbulk.exception.BadRequestException;
import com.freshbulk.exception.ResourceNotFoundException;
import com.freshbulk.repository.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Handles customer/user privacy access, data portability exports, correction requests,
 * and deletion requests while preserving financial, tax, and ledger records required by law.
 */
@Service
@RequiredArgsConstructor
public class PrivacyService {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final OrderRepository orderRepository;
    private final PrivacyRequestRepository privacyRequestRepository;
    private final ErpAuditService erpAuditService;

    @Transactional(readOnly = true)
    public Map<String, Object> exportUserPersonalData(Long userId) {
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        var addresses = addressRepository.findByUserIdOrderByIsDefaultDescCreatedAtDesc(userId).stream()
                .map(a -> Map.of(
                        "city", a.getCity(),
                        "state", a.getState(),
                        "postalCode", a.getPostalCode(),
                        "addressLine1", a.getAddressLine1()
                ))
                .toList();

        int orderCount = orderRepository.findByCustomerId(userId).size();

        Map<String, Object> export = new LinkedHashMap<>();
        export.put("exportedAt", Instant.now().toString());
        export.put("account", Map.of(
                "fullName", u.getFullName(),
                "email", u.getEmail(),
                "phoneNumber", u.getPhoneNumber(),
                "accountStatus", u.getAccountStatus().name(),
                "emailVerified", u.isEmailVerified()
        ));
        export.put("savedAddressesCount", addresses.size());
        export.put("addresses", addresses);
        export.put("orderHistoryCount", orderCount);
        export.put("retentionPolicyNote", "Financial invoices, GST records, and customer ledger history are retained as required by Indian accounting regulations even after account closure.");
        return export;
    }

    @Transactional
    public Map<String, Object> submitRequest(Long userId, String requestType, String reason) {
        String type = requestType != null ? requestType.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("DATA_EXPORT", "DATA_CORRECTION", "ACCOUNT_DELETION").contains(type)) {
            throw new BadRequestException("Supported request types: DATA_EXPORT, DATA_CORRECTION, ACCOUNT_DELETION");
        }
        User u = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        PrivacyRequest pr = privacyRequestRepository.save(PrivacyRequest.builder()
                .requestCode("PRV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                .user(u)
                .requestType(type)
                .requestStatus("PENDING")
                .reason(reason)
                .build());
        return toDto(pr);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getMyRequests(Long userId) {
        return privacyRequestRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getAllRequestsAdmin() {
        return privacyRequestRepository.findTop100ByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public Map<String, Object> processRequestAdmin(
            Long requestId, String status, String resolutionNotes, Long adminId, HttpServletRequest httpRequest
    ) {
        String nextStatus = status != null ? status.trim().toUpperCase(Locale.ROOT) : "";
        if (!Set.of("APPROVED", "COMPLETED", "REJECTED").contains(nextStatus)) {
            throw new BadRequestException("Valid statuses: APPROVED, COMPLETED, REJECTED");
        }
        PrivacyRequest pr = privacyRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Privacy request not found: " + requestId));
        pr.setRequestStatus(nextStatus);
        pr.setResolutionNotes(resolutionNotes);
        pr.setProcessedBy(adminId);
        pr.setProcessedAt(Instant.now());
        pr = privacyRequestRepository.save(pr);

        erpAuditService.record(adminId, "ADMIN", "PRIVACY_REQUEST_PROCESSED", "PRIVACY_REQUEST",
                pr.getId(), Map.of(), Map.of("status", nextStatus, "type", pr.getRequestType()),
                "Processed privacy request while preserving statutory financial records.", httpRequest);
        return toDto(pr);
    }

    private Map<String, Object> toDto(PrivacyRequest p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("requestCode", p.getRequestCode());
        m.put("userEmail", p.getUser() != null ? p.getUser().getEmail() : "-");
        m.put("requestType", p.getRequestType());
        m.put("requestStatus", p.getRequestStatus());
        m.put("reason", p.getReason());
        m.put("resolutionNotes", p.getResolutionNotes());
        m.put("createdAt", p.getCreatedAt());
        m.put("processedAt", p.getProcessedAt());
        return m;
    }
}
