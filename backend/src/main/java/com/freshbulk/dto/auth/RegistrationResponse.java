package com.freshbulk.dto.auth;

import com.freshbulk.enums.AccountStatus;
import com.freshbulk.enums.RoleName;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RegistrationResponse {
    private Long userId;
    private String email;
    private RoleName role;
    private AccountStatus accountStatus;
    private boolean emailVerificationRequired;
    private boolean adminApprovalRequired;
    private boolean verificationEmailDispatched;
}
