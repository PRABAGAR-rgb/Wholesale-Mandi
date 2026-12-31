package com.freshbulk.dto.admin;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.AvailabilityStatus;
import com.freshbulk.enums.VerificationStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class DeliveryPartnerApplicationDto {
    private Long id;
    private Long userId;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String profileImageUrl;
    private AccountStatus accountStatus;
    private boolean emailVerified;
    private String vehicleType;
    private String vehicleNumber;
    private AvailabilityStatus availabilityStatus;
    private VerificationStatus verificationStatus;
    private String rejectionReason;
    private Instant createdAt;
}
