package com.paylink.payment.domain.model;

import com.paylink.payment.domain.exception.InvalidPaymentTransitionException;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class Payment {

    public static final int MAX_UNKNOWN_RETRIES = 3;

    private final UUID paymentId;
    private final String paymentReference;
    private final String idempotencyKey;
    private final String requestHash;
    private final UUID customerId;
    private final UUID initiatedByUserId;
    private final UUID agentId;
    private final UUID fundingWalletId;
    private UUID holdId;
    private final UUID billerId;
    private final UUID serviceId;
    private final UUID inquiryId;
    private final UUID promotionId;
    private final PaymentChannel channel;
    private final boolean cashCollected;
    private final String billerAccountRef;
    private final Map<String, String> inputPayload;
    private final Money principalAmount;
    private final Money feeAmount;
    private final Money commissionAmount;
    private final Money totalAmount;
    private PaymentStatus state;
    private String billerTxRef;
    private String failureReason;
    private int retryCount;
    private Instant nextRetryAt;
    private Instant callbackDeadline;
    private final Instant occurredAt;
    private Instant updatedAt;
    private final List<PaymentTransitionRecord> history;

    public Payment(
            UUID paymentId,
            String paymentReference,
            String idempotencyKey,
            String requestHash,
            UUID customerId,
            UUID initiatedByUserId,
            UUID agentId,
            UUID fundingWalletId,
            UUID holdId,
            UUID billerId,
            UUID serviceId,
            UUID inquiryId,
            UUID promotionId,
            PaymentChannel channel,
            boolean cashCollected,
            String billerAccountRef,
            Map<String, String> inputPayload,
            Money principalAmount,
            Money feeAmount,
            Money commissionAmount,
            Money totalAmount,
            PaymentStatus state,
            String billerTxRef,
            String failureReason,
            int retryCount,
            Instant nextRetryAt,
            Instant callbackDeadline,
            Instant occurredAt,
            Instant updatedAt,
            List<PaymentTransitionRecord> history
    ) {
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId is required");
        this.paymentReference = Objects.requireNonNull(paymentReference, "paymentReference is required");
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey, "idempotencyKey is required");
        this.requestHash = Objects.requireNonNull(requestHash, "requestHash is required");
        this.customerId = customerId;
        this.initiatedByUserId = Objects.requireNonNull(initiatedByUserId, "initiatedByUserId is required");
        this.agentId = agentId;
        this.fundingWalletId = fundingWalletId;
        this.holdId = holdId;
        this.billerId = Objects.requireNonNull(billerId, "billerId is required");
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId is required");
        this.inquiryId = inquiryId;
        this.promotionId = promotionId;
        this.channel = Objects.requireNonNull(channel, "channel is required");
        this.cashCollected = cashCollected;
        this.billerAccountRef = Objects.requireNonNull(billerAccountRef, "billerAccountRef is required");
        this.inputPayload = inputPayload != null ? Map.copyOf(inputPayload) : Map.of();
        this.principalAmount = Objects.requireNonNull(principalAmount, "principalAmount is required");
        this.feeAmount = Objects.requireNonNull(feeAmount, "feeAmount is required");
        this.commissionAmount = Objects.requireNonNull(commissionAmount, "commissionAmount is required");
        this.totalAmount = Objects.requireNonNull(totalAmount, "totalAmount is required");
        this.state = Objects.requireNonNull(state, "state is required");
        this.billerTxRef = billerTxRef;
        this.failureReason = failureReason;
        this.retryCount = retryCount;
        this.nextRetryAt = nextRetryAt;
        this.callbackDeadline = callbackDeadline;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt is required");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt is required");
        this.history = new ArrayList<>(history != null ? history : List.of());
    }

    public static Payment initiate(
            String paymentReference,
            String idempotencyKey,
            String requestHash,
            UUID customerId,
            UUID initiatedByUserId,
            UUID agentId,
            UUID fundingWalletId,
            UUID billerId,
            UUID serviceId,
            UUID inquiryId,
            UUID promotionId,
            PaymentChannel channel,
            boolean cashCollected,
            String billerAccountRef,
            Map<String, String> inputPayload,
            Money principalAmount,
            Money feeAmount,
            Money commissionAmount,
            Instant now
    ) {
        Money total = principalAmount.add(feeAmount);
        PaymentTransitionRecord initialRecord = new PaymentTransitionRecord(
                UUID.randomUUID(),
                null,
                PaymentStatus.INITIATED,
                "Payment initiated",
                now
        );
        return new Payment(
                UUID.randomUUID(),
                paymentReference,
                idempotencyKey,
                requestHash,
                customerId,
                initiatedByUserId,
                agentId,
                fundingWalletId,
                null,
                billerId,
                serviceId,
                inquiryId,
                promotionId,
                channel,
                cashCollected,
                billerAccountRef,
                inputPayload,
                principalAmount,
                feeAmount,
                commissionAmount,
                total,
                PaymentStatus.INITIATED,
                null,
                null,
                0,
                null,
                null,
                now,
                now,
                List.of(initialRecord)
        );
    }

    public PaymentTransitionRecord transitionTo(PaymentStatus targetState, String reason, Instant at) {
        Objects.requireNonNull(targetState, "targetState is required");
        Objects.requireNonNull(at, "timestamp is required");

        Set<PaymentStatus> allowedTargets = switch (this.state) {
            case INITIATED -> Set.of(PaymentStatus.FUNDS_HELD, PaymentStatus.REJECTED);
            case FUNDS_HELD -> Set.of(PaymentStatus.SENT_TO_BILLER);
            case SENT_TO_BILLER -> Set.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED, PaymentStatus.UNKNOWN);
            case UNKNOWN -> Set.of(PaymentStatus.COMPLETED, PaymentStatus.FAILED);
            case FAILED -> Set.of(PaymentStatus.REFUNDED);
            case COMPLETED, REJECTED, REFUNDED -> Set.of();
        };

        if (!allowedTargets.contains(targetState)) {
            throw new InvalidPaymentTransitionException(this.state, targetState);
        }

        PaymentStatus previous = this.state;
        this.state = targetState;
        this.updatedAt = at;

        if (targetState == PaymentStatus.UNKNOWN) {
            this.nextRetryAt = at.plus(Duration.ofMinutes(1));
        } else {
            this.nextRetryAt = null;
        }

        if (targetState == PaymentStatus.FAILED || targetState == PaymentStatus.REJECTED) {
            this.failureReason = reason;
        }

        PaymentTransitionRecord record = new PaymentTransitionRecord(
                UUID.randomUUID(),
                previous,
                targetState,
                reason != null && !reason.isBlank() ? reason : "Transition to " + targetState,
                at
        );
        this.history.add(record);
        return record;
    }

    public boolean canRetry() {
        return this.state == PaymentStatus.UNKNOWN && this.retryCount < MAX_UNKNOWN_RETRIES;
    }

    public void recordUnknownRequeryAttempt(Instant at) {
        if (!canRetry()) {
            throw new IllegalStateException("Payment cannot be re-queried in state " + this.state);
        }
        this.retryCount++;
        this.updatedAt = at;
        this.nextRetryAt = switch (this.retryCount) {
            case 1 -> at.plus(Duration.ofMinutes(5));
            case 2 -> at.plus(Duration.ofMinutes(15));
            default -> null;
        };
    }

    public boolean isTerminal() {
        return this.state == PaymentStatus.COMPLETED
                || this.state == PaymentStatus.REJECTED
                || this.state == PaymentStatus.REFUNDED;
    }

    public void attachHold(UUID holdId) {
        this.holdId = Objects.requireNonNull(holdId, "holdId is required");
    }

    public void assignBillerTxRef(String billerTxRef) {
        this.billerTxRef = billerTxRef;
    }

    public void assignCallbackDeadline(Instant callbackDeadline) {
        this.callbackDeadline = callbackDeadline;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public UUID getInitiatedByUserId() {
        return initiatedByUserId;
    }

    public UUID getAgentId() {
        return agentId;
    }

    public UUID getFundingWalletId() {
        return fundingWalletId;
    }

    public UUID getHoldId() {
        return holdId;
    }

    public UUID getBillerId() {
        return billerId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public UUID getInquiryId() {
        return inquiryId;
    }

    public UUID getPromotionId() {
        return promotionId;
    }

    public PaymentChannel getChannel() {
        return channel;
    }

    public boolean isCashCollected() {
        return cashCollected;
    }

    public String getBillerAccountRef() {
        return billerAccountRef;
    }

    public Map<String, String> getInputPayload() {
        return inputPayload;
    }

    public Money getPrincipalAmount() {
        return principalAmount;
    }

    public Money getFeeAmount() {
        return feeAmount;
    }

    public Money getCommissionAmount() {
        return commissionAmount;
    }

    public Money getTotalAmount() {
        return totalAmount;
    }

    public PaymentStatus getState() {
        return state;
    }

    public String getBillerTxRef() {
        return billerTxRef;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public Instant getNextRetryAt() {
        return nextRetryAt;
    }

    public Instant getCallbackDeadline() {
        return callbackDeadline;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<PaymentTransitionRecord> getHistory() {
        return Collections.unmodifiableList(history);
    }
}