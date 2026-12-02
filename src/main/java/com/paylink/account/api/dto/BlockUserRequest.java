// 4. BlockUserRequest.java
package com.paylink.account.api.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.UUID;

public record BlockUserRequest(
        UUID actorUserId,
        String triggerType,
        @NotBlank(message = "reason is required") String reason,
        Integer durationMinutes
) {}