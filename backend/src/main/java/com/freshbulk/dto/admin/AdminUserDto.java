package com.freshbulk.dto.admin;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import com.freshbulk.enums.VerificationStatus;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class AdminUserDto {
    private Long id;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String profileImageUrl;
    private AccountStatus accountStatus;
    private boolean emailVerified;
    private boolean phoneVerified;
    private boolean passwordChangeRequired;
    private List<RoleName> roles;
    private VerificationStatus businessVerificationStatus;
    private Instant lastLoginAt;
    private Instant createdAt;
}
