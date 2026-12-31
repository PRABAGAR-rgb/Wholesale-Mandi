package com.freshbulk.dto.email;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class VerifyEmailOtpRequest {

    @Email(message = "Please provide a valid email address")
    private String email;

    @Pattern(regexp = "^$|^[0-9]{6}$", message = "Verification OTP must be 6 digits")
    private String otp;

    private String token;
}
