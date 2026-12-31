package com.freshbulk.dto.email;

import com.freshbulk.enums.EmailType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class SendTestEmailRequest {

    @NotBlank(message = "Recipient email is required")
    @Email(message = "Please provide a valid email address")
    private String recipientEmail;

    @NotNull(message = "Template selection is required")
    private EmailType templateType;

    private boolean confirmed;
}
