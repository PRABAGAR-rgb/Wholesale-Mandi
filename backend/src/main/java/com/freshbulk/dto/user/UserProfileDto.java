package com.freshbulk.dto.user;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class UserProfileDto {
    private Long id;
    private String fullName;
    private String email;
    private String phoneNumber;
    private String profileImageUrl;
    private AccountStatus accountStatus;
    private boolean emailVerified;
    private Instant emailVerifiedAt;
    private boolean phoneVerified;
    private boolean passwordChangeRequired;
    private List<RoleName> roles;
    private Instant lastLoginAt;
    private Instant createdAt;
}
