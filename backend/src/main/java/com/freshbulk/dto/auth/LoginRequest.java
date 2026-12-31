package com.freshbulk.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Size(max = 180)
    private String email;

    @NotBlank(message = "Password is required")
    @Size(max = 256)
    private String password;

    @Size(max = 64)
    private String clientInstanceId;
}
