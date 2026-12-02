package com.paylink.payment.infrastructure.persistence;

import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class PaymentEntity {

    @Id
    @Column(name = "payment_id", nullable = false, updatable = false)
    private UUID paymentId;

    @Column(name = "payment_reference", nullable = false, unique = true, length = 80, updatable = false)
    private String paymentReference;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 120, updatable = false)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 128, updatable = false)
    private String requestHash;

    @Column(name = "customer_id", updatable = false)
    private UUID customerId;

    @Column(name = "initiated_by_user_id", nullable = false, updatable = false)
    private UUID initiatedByUserId;

    @Column(name = "agent_id", updatable = false)
    private UUID agentId;

    @Column(name = "funding_wallet_id", updatable = false)
    private UUID fundingWalletId;

    @Column(name = "hold_id", unique = true)
    private UUID holdId;

    @Column(name = "biller_id", nullable = false, updatable = false)
    private UUID billerId;

    @Column(name = "service_id", nullable = false, updatable = false)
    private UUID serviceId;

    @Column(name = "inquiry_id", updatable = false)
    private UUID inquiryId;

    @Column(name = "promotion_id", updatable = false)
    private UUID promotionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 30, updatable = false)
    private PaymentChannel channel;

    @Column(name = "is_cash_collected", nullable = false, updatable = false)
    private boolean cashCollected;

    @Column(name = "biller_account_ref", nullable = false, length = 100, updatable = false)
    private String billerAccountRef;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "input_payload", columnDefinition = "jsonb", nullable = false, updatable = false)
    private Map<String, String> inputPayload;

    @Column(name = "principal_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal principalAmountEgp;

    @Column(name = "fee_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal feeAmountEgp;

    @Column(name = "commission_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal commissionAmountEgp;

    @Column(name = "total_amount_egp", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal totalAmountEgp;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 30)
    private PaymentStatus state;

    @Column(name = "biller_tx_ref", length = 120)
    private String billerTxRef;

    @Column(name = "failure_reason", columnDefinition = "text")
    private String failureReason;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "callback_deadline")
    private Instant callbackDeadline;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PaymentEntity() {
    }

    public PaymentEntity(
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
            BigDecimal principalAmountEgp,
            BigDecimal feeAmountEgp,
            BigDecimal commissionAmountEgp,
            BigDecimal totalAmountEgp,
            PaymentStatus state,
            String billerTxRef,
            String failureReason,
            int retryCount,
            Instant nextRetryAt,
            Instant callbackDeadline,
            Instant occurredAt,
            Instant updatedAt
    ) {
        this.paymentId = paymentId;
        this.paymentReference = paymentReference;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.customerId = customerId;
        this.initiatedByUserId = initiatedByUserId;
        this.agentId = agentId;
        this.fundingWalletId = fundingWalletId;
        this.holdId = holdId;
        this.billerId = billerId;
        this.serviceId = serviceId;
        this.inquiryId = inquiryId;
        this.promotionId = promotionId;
        this.channel = channel;
        this.cashCollected = cashCollected;
        this.billerAccountRef = billerAccountRef;
        this.inputPayload = inputPayload;
        this.principalAmountEgp = principalAmountEgp;
        this.feeAmountEgp = feeAmountEgp;
        this.commissionAmountEgp = commissionAmountEgp;
        this.totalAmountEgp = totalAmountEgp;
        this.state = state;
        this.billerTxRef = billerTxRef;
        this.failureReason = failureReason;
        this.retryCount = retryCount;
        this.nextRetryAt = nextRetryAt;
        this.callbackDeadline = callbackDeadline;
        this.occurredAt = occurredAt;
        this.updatedAt = updatedAt;
    }

    public void applyMutableUpdates(
            UUID holdId,
            PaymentStatus state,
            String billerTxRef,
            String failureReason,
            int retryCount,
            Instant nextRetryAt,
            Instant callbackDeadline,
            Instant updatedAt
    ) {
        this.holdId = holdId;
        this.state = state;
        this.billerTxRef = billerTxRef;
        this.failureReason = failureReason;
        this.retryCount = retryCount;
        this.nextRetryAt = nextRetryAt;
        this.callbackDeadline = callbackDeadline;
        this.updatedAt = updatedAt;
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

    public BigDecimal getPrincipalAmountEgp() {
        return principalAmountEgp;
    }

    public BigDecimal getFeeAmountEgp() {
        return feeAmountEgp;
    }

    public BigDecimal getCommissionAmountEgp() {
        return commissionAmountEgp;
    }

    public BigDecimal getTotalAmountEgp() {
        return totalAmountEgp;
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

    public Long getVersion() {
        return version;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}