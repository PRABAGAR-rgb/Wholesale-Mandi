package com.freshbulk.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.util.StringUtils;

@Data
public class ResetPasswordRequest {

    private String token;

    private String resetToken;

    @NotBlank(message = "New password is required")
    @Size(min = 12, max = 256, message = "Password must be at least 12 characters")
    private String newPassword;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;

    public String getEffectiveToken() {
        if (StringUtils.hasText(resetToken)) {
            return resetToken.trim();
        }
        return StringUtils.hasText(token) ? token.trim() : "";
    }
}
