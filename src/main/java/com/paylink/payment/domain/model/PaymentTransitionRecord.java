package com.paylink.payment.domain.model;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.time.Instant;
import java.util.UUID;

public record PaymentTransitionRecord(
        UUID historyId,
        PaymentStatus previousState,
        PaymentStatus newState,
        String reason,
        Instant changedAt
) {
}