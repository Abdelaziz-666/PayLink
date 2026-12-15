package com.paylink.billerintegration.infrastructure.persistence.entity;

import com.paylink.billerintegration.domain.model.BillerCallbackRecord.CallbackStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "biller_callbacks")
public class BillerCallbackEntity {

    @Id
    @Column(name = "callback_id", nullable = false)
    private UUID callbackId;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "biller_id", nullable = false)
    private UUID billerId;

    @Column(name = "payment_reference", nullable = false, length = 80)
    private String paymentReference;

    @Column(name = "external_event_id", nullable = false, unique = true, length = 120)
    private String externalEventId;

    @Column(name = "payload_hash", nullable = false, length = 128)
    private String payloadHash;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_payload", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> rawPayload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CallbackStatus status;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    @Column(name = "processed_at")
    private Instant processedAt;

    protected BillerCallbackEntity() {}

    public BillerCallbackEntity(UUID callbackId, UUID paymentId, UUID billerId, String paymentReference,
                                String externalEventId, String payloadHash, Map<String, Object> rawPayload,
                                CallbackStatus status, Instant receivedAt, Instant processedAt) {
        this.callbackId = callbackId;
        this.paymentId = paymentId;
        this.billerId = billerId;
        this.paymentReference = paymentReference;
        this.externalEventId = externalEventId;
        this.payloadHash = payloadHash;
        this.rawPayload = rawPayload;
        this.status = status;
        this.receivedAt = receivedAt;
        this.processedAt = processedAt;
    }

    public UUID getCallbackId() { return callbackId; }
    public UUID getPaymentId() { return paymentId; }
    public UUID getBillerId() { return billerId; }
    public String getPaymentReference() { return paymentReference; }
    public String getExternalEventId() { return externalEventId; }
    public String getPayloadHash() { return payloadHash; }
    public Map<String, Object> getRawPayload() { return rawPayload; }
    public CallbackStatus getStatus() { return status; }
    public Instant getReceivedAt() { return receivedAt; }
    public Instant getProcessedAt() { return processedAt; }
}