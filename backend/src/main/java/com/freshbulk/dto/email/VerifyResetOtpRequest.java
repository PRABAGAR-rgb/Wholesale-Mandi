package com.freshbulk.dto.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class VerifyResetOtpRequest {

    @NotBlank(message = "Email address is required")
    @Email(message = "Please provide a valid email address")
    private String email;

    @NotBlank(message = "Verification OTP is required")
    @Pattern(regexp = "^[0-9]{6}$", message = "Reset OTP must be 6 digits")
    private String otp;
}
