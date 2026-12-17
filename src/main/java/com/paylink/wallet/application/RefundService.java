package com.paylink.wallet.application;

import com.paylink.shared.domain.enums.SharedEnums.LedgerEntryType;
import com.paylink.shared.domain.enums.SharedEnums.WalletType;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.AuditLogPort;
import com.paylink.shared.ports.AuditLogPort.AuditCommand;
import com.paylink.shared.ports.PaymentLookupPort;
import com.paylink.shared.ports.PaymentLookupPort.PaymentSummary;
import com.paylink.wallet.domain.enums.RefundStatus;
import com.paylink.wallet.domain.model.LedgerEntry;
import com.paylink.wallet.domain.model.RefundRequest;
import com.paylink.wallet.domain.model.Wallet;
import com.paylink.wallet.domain.service.RefundPolicyService;
import com.paylink.wallet.infrastructure.persistence.*;
import org.springframework.beans.factory.ObjectProvider;
import com.paylink.shared.domain.event.DomainEvent.RefundOutcomeEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

@Service
public class RefundService {

    private final RefundRequestJpaRepository refundRepository;
    private final WalletJpaRepository walletRepository;
    private final LedgerEntryJpaRepository ledgerEntryRepository;
    private final WalletLedgerService walletLedgerService;
    private final ObjectProvider<PaymentLookupPort> paymentLookupPortProvider;
    private final ObjectProvider<AuditLogPort> auditLogPortProvider;
    private final RefundPolicyService refundPolicyService = new RefundPolicyService();
    private ApplicationEventPublisher eventPublisher;

    @Autowired(required = false)
    public void setEventPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public RefundService(
            RefundRequestJpaRepository refundRepository,
            WalletJpaRepository walletRepository,
            LedgerEntryJpaRepository ledgerEntryRepository,
            WalletLedgerService walletLedgerService,
            ObjectProvider<PaymentLookupPort> paymentLookupPortProvider,
            ObjectProvider<AuditLogPort> auditLogPortProvider
    ) {
        this.refundRepository = refundRepository;
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.walletLedgerService = walletLedgerService;
        this.paymentLookupPortProvider = paymentLookupPortProvider;
        this.auditLogPortProvider = auditLogPortProvider;
    }

    @Transactional
    public RefundRequestEntity createRefundRequest(String paymentReference, UUID requestedByUserId, String reason) {
        Objects.requireNonNull(paymentReference, "paymentReference cannot be null");
        Objects.requireNonNull(requestedByUserId, "requestedByUserId cannot be null");
        PaymentLookupPort lookupPort = paymentLookupPortProvider.getIfAvailable();
        if (lookupPort == null) throw new IllegalStateException("PaymentLookupPort bean is not configured");
        PaymentSummary payment = lookupPort.findByReference(paymentReference.trim())
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + paymentReference));
        return createRefundRequestFromSummary(payment, requestedByUserId, reason);
    }

    @Transactional
    public RefundRequestEntity createRefundRequestFromSummary(PaymentSummary payment, UUID requestedByUserId, String reason) {
        boolean hasExisting = refundRepository.existsByPaymentIdAndStatusIn(payment.paymentId(), List.of(RefundStatus.PENDING, RefundStatus.APPROVED));
        RefundRequest domainRefund = refundPolicyService.createRefundRequest(payment, requestedByUserId, hasExisting, reason, Instant.now());
        RefundRequestEntity saved = refundRepository.save(new RefundRequestEntity(
                domainRefund.getRefundId(),
                domainRefund.getPaymentId(),
                domainRefund.getPaymentReference(),
                domainRefund.getRequestedByUserId(),
                domainRefund.getAgentId(),
                domainRefund.getRefundAmount().amount(),
                domainRefund.getReversedCommission().amount(),
                domainRefund.getStatus(),
                domainRefund.getReason(),
                domainRefund.getCreatedAt()
        ));
        recordAudit(requestedByUserId, null, "REFUND_REQUEST_CREATED", saved.getRefundId(), domainRefund.getRefundAmount(),
                null, Map.of("paymentId", payment.paymentId().toString(), "status", "PENDING"), reason);
        return saved;
    }

    @Transactional
    public RefundRequestEntity approveRefund(UUID refundId, UUID supportUserId, String reviewNote) {
        Objects.requireNonNull(refundId, "refundId cannot be null");
        Objects.requireNonNull(supportUserId, "supportUserId cannot be null");

        RefundRequestEntity entity = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found: " + refundId));
        RefundRequest domainRefund = toDomainRefund(entity);
        Instant now = Instant.now();
        domainRefund.approve(supportUserId, reviewNote, now);

        String ref = (domainRefund.getPaymentReference() != null && !domainRefund.getPaymentReference().isBlank())
                ? domainRefund.getPaymentReference().trim()
                : "REFUND-" + refundId;

        WalletEntity customerWalletEntity = walletRepository.findByUserIdAndWalletTypeForUpdate(domainRefund.getRequestedByUserId(), WalletType.CUSTOMER)
                .orElseThrow(() -> new IllegalArgumentException("Customer wallet not found for user: " + domainRefund.getRequestedByUserId()));

        Wallet domainCustomerWallet = walletLedgerService.toDomainWallet(customerWalletEntity);
        LedgerEntry refundCreditEntry = domainCustomerWallet.credit(
                domainRefund.getRefundAmount(), LedgerEntryType.REFUND_CREDIT, ref, "refund-credit-" + refundId,
                "Approved refund for payment " + ref, domainRefund.getPaymentId(), null, refundId, now
        );
        customerWalletEntity.setTotalBalanceEgp(domainCustomerWallet.getTotalBalance().amount());
        walletRepository.save(customerWalletEntity);
        LedgerEntryEntity savedCreditLedger = ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(refundCreditEntry));

        if (domainRefund.hasCommissionToReverse()) {
            UUID agentId = domainRefund.getAgentId();
            if (agentId == null) {
                throw new IllegalStateException("Refund requires agent commission reversal but agentId is missing on refund request: " + refundId);
            }
            WalletEntity agentCommissionEntity = walletRepository.findByUserIdAndWalletTypeForUpdate(agentId, WalletType.AGENT_COMMISSION)
                    .orElseThrow(() -> new IllegalArgumentException("Agent commission wallet not found for agent: " + agentId));
            Wallet domainCommissionWallet = walletLedgerService.toDomainWallet(agentCommissionEntity);
            LedgerEntry reversalEntry = domainCommissionWallet.debit(
                    domainRefund.getReversedCommission(), LedgerEntryType.COMMISSION_REVERSAL, ref,
                    "Commission reversal due to approved refund " + refundId, domainRefund.getPaymentId(), refundId, now
            );
            agentCommissionEntity.setTotalBalanceEgp(domainCommissionWallet.getTotalBalance().amount());
            walletRepository.save(agentCommissionEntity);
            ledgerEntryRepository.save(walletLedgerService.toLedgerEntryEntity(reversalEntry));
        }

        entity.setStatus(domainRefund.getStatus());
        entity.setReviewedBySupportId(domainRefund.getReviewedBySupportId());
        entity.setReviewNote(domainRefund.getReviewNote());
        entity.setReviewedAt(domainRefund.getReviewedAt());
        RefundRequestEntity saved = refundRepository.save(entity);
        recordAudit(supportUserId, savedCreditLedger.getEntryId(), "REFUND_REQUEST_APPROVED", refundId, domainRefund.getRefundAmount(),
                Map.of("status", "PENDING"), Map.of("status", "APPROVED"), reviewNote);
        if (eventPublisher != null) { eventPublisher.publishEvent(new RefundOutcomeEvent(refundId, domainRefund.getPaymentId(), ref, domainRefund.getRequestedByUserId(), true, domainRefund.getRefundAmount(), reviewNote != null ? reviewNote : "Approved by support", now)); }
        return saved;
    }

    @Transactional
    public RefundRequestEntity rejectRefund(UUID refundId, UUID supportUserId, String reviewNote) {
        Objects.requireNonNull(refundId, "refundId cannot be null");
        Objects.requireNonNull(supportUserId, "supportUserId cannot be null");
        RefundRequestEntity entity = refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new IllegalArgumentException("Refund request not found: " + refundId));
        RefundRequest domainRefund = toDomainRefund(entity);
        domainRefund.reject(supportUserId, reviewNote, Instant.now());

        entity.setStatus(domainRefund.getStatus());
        entity.setReviewedBySupportId(domainRefund.getReviewedBySupportId());
        entity.setReviewNote(domainRefund.getReviewNote());
        entity.setReviewedAt(domainRefund.getReviewedAt());
        RefundRequestEntity saved = refundRepository.save(entity);
        recordAudit(supportUserId, null, "REFUND_REQUEST_REJECTED", refundId, domainRefund.getRefundAmount(),
                Map.of("status", "PENDING"), Map.of("status", "REJECTED"), reviewNote);
        if (eventPublisher != null) { String ref = (domainRefund.getPaymentReference() != null && !domainRefund.getPaymentReference().isBlank()) ? domainRefund.getPaymentReference().trim() : "REFUND-" + refundId; eventPublisher.publishEvent(new RefundOutcomeEvent(refundId, domainRefund.getPaymentId(), ref, domainRefund.getRequestedByUserId(), false, domainRefund.getRefundAmount(), reviewNote != null ? reviewNote : "Rejected by support", Instant.now())); }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<RefundRequestEntity> getPendingRefunds() {
        return refundRepository.findByStatusOrderByCreatedAtAsc(RefundStatus.PENDING);
    }

    @Transactional(readOnly = true)
    public List<RefundRequestEntity> getCustomerRefunds(UUID customerId) {
        return refundRepository.findByRequestedByUserIdOrderByCreatedAtDesc(customerId);
    }

    private RefundRequest toDomainRefund(RefundRequestEntity entity) {
        return new RefundRequest(
                entity.getRefundId(),
                entity.getPaymentId(),
                entity.getPaymentReference(),
                entity.getRequestedByUserId(),
                entity.getAgentId(),
                entity.getReviewedBySupportId(),
                Money.ofEgp(entity.getRefundAmountEgp()),
                Money.ofEgp(entity.getReversedCommissionEgp()),
                entity.getStatus(),
                entity.getReason(),
                entity.getReviewNote(),
                entity.getCreatedAt(),
                entity.getReviewedAt()
        );
    }

    private void recordAudit(UUID actorUserId, UUID ledgerEntryId, String actionType, UUID refundId, Money amount, Map<String, Object> oldValue, Map<String, Object> newValue, String reason) {
        AuditLogPort auditLogPort = auditLogPortProvider.getIfAvailable();
        if (auditLogPort != null) {
            auditLogPort.record(new AuditCommand(actorUserId, ledgerEntryId, "USER", actionType, "REFUND_REQUEST", refundId, amount, oldValue, newValue, reason));
        }
    }
}