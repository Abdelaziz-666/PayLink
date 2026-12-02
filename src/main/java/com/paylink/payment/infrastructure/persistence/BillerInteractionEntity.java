package com.paylink.payment.infrastructure.persistence;

import com.paylink.payment.domain.enums.InteractionOutcome;
import com.paylink.payment.domain.enums.InteractionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "biller_interactions")
public class BillerInteractionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "interaction_id", nullable = false, updatable = false)
    private UUID interactionId;

    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "attempt_number", nullable = false, updatable = false)
    private int attemptNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "interaction_type", nullable = false, length = 30, updatable = false)
    private InteractionType interactionType;

    @Column(name = "request_reference", nullable = false, unique = true, length = 120, updatable = false)
    private String requestReference;

    @Column(name = "response_code", length = 40, updatable = false)
    private String responseCode;

    @Column(name = "response_message", columnDefinition = "text", updatable = false)
    private String responseMessage;

    @Column(name = "external_reference", length = 120, updatable = false)
    private String externalReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 20, updatable = false)
    private InteractionOutcome outcome;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    @Column(name = "responded_at", updatable = false)
    private Instant respondedAt;

    protected BillerInteractionEntity() {
    }

    public BillerInteractionEntity(
            UUID paymentId,
            int attemptNumber,
            InteractionType interactionType,
            String requestReference,
            String responseCode,
            String responseMessage,
            String externalReference,
            InteractionOutcome outcome,
            Instant sentAt,
            Instant respondedAt
    ) {
        this.paymentId = paymentId;
        this.attemptNumber = attemptNumber;
        this.interactionType = interactionType;
        this.requestReference = requestReference;
        this.responseCode = responseCode;
        this.responseMessage = responseMessage;
        this.externalReference = externalReference;
        this.outcome = outcome;
        this.sentAt = sentAt;
        this.respondedAt = respondedAt;
    }

    public UUID getInteractionId() {
        return interactionId;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public int getAttemptNumber() {
        return attemptNumber;
    }

    public InteractionType getInteractionType() {
        return interactionType;
    }

    public String getRequestReference() {
        return requestReference;
    }

    public String getResponseCode() {
        return responseCode;
    }

    public String getResponseMessage() {
        return responseMessage;
    }

    public String getExternalReference() {
        return externalReference;
    }

    public InteractionOutcome getOutcome() {
        return outcome;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getRespondedAt() {
        return respondedAt;
    }
}