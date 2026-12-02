package com.paylink.payment.api.dto;

import com.paylink.audit.infrastructure.persistence.AuditLogEntity;
import com.paylink.payment.application.PaymentQueryService.PaymentFullHistoryView;
import com.paylink.payment.domain.enums.InteractionOutcome;
import com.paylink.payment.domain.enums.InteractionType;
import com.paylink.payment.infrastructure.persistence.BillerInteractionEntity;
import com.paylink.payment.infrastructure.persistence.PaymentEntity;
import com.paylink.payment.infrastructure.persistence.PaymentStateHistoryEntity;
import com.paylink.shared.domain.enums.SharedEnums.PaymentChannel;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record SupportPaymentHistoryResponse(
        UUID paymentId,
        String paymentReference,
        UUID customerId,
        UUID initiatedByUserId,
        UUID agentId,
        UUID fundingWalletId,
        UUID holdId,
        UUID billerId,
        UUID serviceId,
        PaymentChannel channel,
        String billerAccountRef,
        BigDecimal principalAmountEgp,
        BigDecimal feeAmountEgp,
        BigDecimal commissionAmountEgp,
        BigDecimal totalAmountEgp,
        PaymentStatus state,
        String billerTxRef,
        String failureReason,
        int retryCount,
        Instant nextRetryAt,
        Instant occurredAt,
        Instant updatedAt,
        List<StateTransitionItem> stateHistory,
        List<BillerInteractionItem> billerInteractions,
        List<AuditItem> auditLogs
) {

    public static SupportPaymentHistoryResponse from(PaymentFullHistoryView view) {
        PaymentEntity p = view.payment();
        return new SupportPaymentHistoryResponse(
                p.getPaymentId(),
                p.getPaymentReference(),
                p.getCustomerId(),
                p.getInitiatedByUserId(),
                p.getAgentId(),
                p.getFundingWalletId(),
                p.getHoldId(),
                p.getBillerId(),
                p.getServiceId(),
                p.getChannel(),
                p.getBillerAccountRef(),
                p.getPrincipalAmountEgp(),
                p.getFeeAmountEgp(),
                p.getCommissionAmountEgp(),
                p.getTotalAmountEgp(),
                p.getState(),
                p.getBillerTxRef(),
                p.getFailureReason(),
                p.getRetryCount(),
                p.getNextRetryAt(),
                p.getOccurredAt(),
                p.getUpdatedAt(),
                view.stateHistory().stream().map(StateTransitionItem::from).toList(),
                view.billerInteractions().stream().map(BillerInteractionItem::from).toList(),
                view.auditLogs().stream().map(AuditItem::from).toList()
        );
    }

    public record StateTransitionItem(
            UUID historyId,
            PaymentStatus previousState,
            PaymentStatus newState,
            String reason,
            Instant changedAt
    ) {
        public static StateTransitionItem from(PaymentStateHistoryEntity entity) {
            return new StateTransitionItem(
                    entity.getHistoryId(),
                    entity.getPreviousState(),
                    entity.getNewState(),
                    entity.getReason(),
                    entity.getChangedAt()
            );
        }
    }

    public record BillerInteractionItem(
            UUID interactionId,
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
        public static BillerInteractionItem from(BillerInteractionEntity entity) {
            return new BillerInteractionItem(
                    entity.getInteractionId(),
                    entity.getAttemptNumber(),
                    entity.getInteractionType(),
                    entity.getRequestReference(),
                    entity.getResponseCode(),
                    entity.getResponseMessage(),
                    entity.getExternalReference(),
                    entity.getOutcome(),
                    entity.getSentAt(),
                    entity.getRespondedAt()
            );
        }
    }

    public record AuditItem(
            UUID auditId,
            UUID actorUserId,
            String actorType,
            String actionType,
            BigDecimal amountEgp,
            Map<String, Object> oldValue,
            Map<String, Object> newValue,
            String reason,
            Instant createdAt
    ) {
        public static AuditItem from(AuditLogEntity entity) {
            return new AuditItem(
                    entity.getAuditId(),
                    entity.getActorUserId(),
                    entity.getActorType(),
                    entity.getActionType(),
                    entity.getAmountEgp(),
                    entity.getOldValue(),
                    entity.getNewValue(),
                    entity.getReason(),
                    entity.getCreatedAt()
            );
        }
    }
}