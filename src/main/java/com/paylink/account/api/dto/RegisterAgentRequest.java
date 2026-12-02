// 2. RegisterAgentRequest.java
package com.paylink.account.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterAgentRequest(
        @NotBlank(message = "firstName is required") String firstName,
        @NotBlank(message = "lastName is required") String lastName,
        @NotBlank(message = "phoneNumber is required") String phoneNumber,
        @NotBlank(message = "email is required") @Email(message = "Invalid email format") String email,
        @NotBlank(message = "password is required") @Size(min = 6, message = "Password must be at least 6 characters") String password,
        @NotBlank(message = "terminalCode is required") String terminalCode
) {}