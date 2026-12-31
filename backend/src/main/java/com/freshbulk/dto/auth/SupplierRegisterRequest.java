package com.freshbulk.dto.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SupplierRegisterRequest {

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

    @NotBlank(message = "Supplier business name is required")
    @Size(min = 2, max = 200)
    private String supplierName;

    @Size(max = 200)
    private String farmName;

    @Size(max = 100)
    private String businessRegistrationNumber;

    @Pattern(
            regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$",
            message = "Invalid Indian GST number format"
    )
    private String gstNumber;

    @NotBlank(message = "Business description is required")
    @Size(min = 10, max = 2000, message = "Business description must be between 10 and 2000 characters")
    private String description;

    @AssertTrue(message = "You must accept the terms and conditions")
    private boolean termsAccepted;
}
