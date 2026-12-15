package com.paylink.billerintegration.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record BillerCallbackRecord(
        UUID callbackId,
        UUID paymentId,
        UUID billerId,
        String paymentReference,
        String externalEventId,
        String payloadHash,
        Map<String, Object> rawPayload,
        CallbackStatus status,
        Instant receivedAt,
        Instant processedAt
) {
    public enum CallbackStatus {
        RECEIVED, PROCESSED, DUPLICATE, FAILED
    }
}