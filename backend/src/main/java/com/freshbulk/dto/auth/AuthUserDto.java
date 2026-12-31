package com.freshbulk.dto.auth;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.PermissionName;
import com.freshbulk.enums.RoleName;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class AuthUserDto {
    private Long id;
    private String fullName;
    private String email;
    private String profileImageUrl;
    private List<RoleName> roles;
    private List<PermissionName> permissions;
    private AccountStatus accountStatus;
    private boolean emailVerified;
    private Instant emailVerifiedAt;
    private boolean phoneVerified;
    private boolean passwordChangeRequired;
}
