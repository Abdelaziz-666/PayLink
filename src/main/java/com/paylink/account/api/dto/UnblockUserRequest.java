// 5. UnblockUserRequest.java
package com.paylink.account.api.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record UnblockUserRequest(
        @NotNull(message = "supportUserId is required") UUID supportUserId
) {}