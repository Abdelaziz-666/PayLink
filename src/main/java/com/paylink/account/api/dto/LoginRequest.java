// 3. LoginRequest.java
package com.paylink.account.api.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "emailOrPhone is required") String emailOrPhone,
        @NotBlank(message = "password is required") String password
) {}