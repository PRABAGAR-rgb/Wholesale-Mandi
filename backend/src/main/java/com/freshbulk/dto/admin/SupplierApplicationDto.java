package com.freshbulk.dto.admin;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.VerificationStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class SupplierApplicationDto {
    private Long id;
    private Long userId;
    private String fullName;
    private String email;
    private String phoneNumber;
    private AccountStatus accountStatus;
    private boolean emailVerified;
    private String supplierName;
    private String farmName;
    private String businessRegistrationNumber;
    private String gstNumber;
    private String description;
    private VerificationStatus verificationStatus;
    private String rejectionReason;
    private Instant createdAt;
}
