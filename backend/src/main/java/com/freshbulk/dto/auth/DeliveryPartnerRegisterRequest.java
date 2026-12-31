package com.freshbulk.dto.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DeliveryPartnerRegisterRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 150)
    private String fullName;

    @NotBlank(message = "Email address is required")
    @Email(message = "Please provide a valid email address")
    @Size(max = 255)
    private String email;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^\\+?[1-9]\\d{6,14}$", message = "Phone number must be 7 to 15 digits (optional leading +)")
    private String phoneNumber;

    @NotBlank(message = "Password is required")
    @Size(min = 12, max = 256, message = "Password must be at least 12 characters")
    private String password;

    @NotBlank(message = "Confirm password is required")
    private String confirmPassword;

    @NotBlank(message = "Vehicle type is required")
    @Pattern(
            regexp = "^(BICYCLE|TWO_WHEELER|AUTO|MINI_TRUCK|TRUCK|OTHER)$",
            message = "Vehicle type must be one of BICYCLE, TWO_WHEELER, AUTO, MINI_TRUCK, TRUCK, OTHER"
    )
    private String vehicleType;

    @NotBlank(message = "Vehicle number is required")
    @Size(min = 4, max = 30)
    private String vehicleNumber;

    @AssertTrue(message = "You must accept the terms and conditions")
    private boolean termsAccepted;
}
