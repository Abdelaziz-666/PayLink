package com.paylink.payment.infrastructure.persistence;

import com.paylink.payment.domain.model.Payment;
import com.paylink.payment.domain.model.PaymentTransitionRecord;
import com.paylink.shared.domain.vo.Money;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PaymentPersistenceMapper {

    public PaymentEntity toNewEntity(Payment payment) {
        return new PaymentEntity(
                payment.getPaymentId(),
                payment.getPaymentReference(),
                payment.getIdempotencyKey(),
                payment.getRequestHash(),
                payment.getCustomerId(),
                payment.getInitiatedByUserId(),
                payment.getAgentId(),
                payment.getFundingWalletId(),
                payment.getHoldId(),
                payment.getBillerId(),
                payment.getServiceId(),
                payment.getInquiryId(),
                payment.getPromotionId(),
                payment.getChannel(),
                payment.isCashCollected(),
                payment.getBillerAccountRef(),
                payment.getInputPayload(),
                payment.getPrincipalAmount().amount(),
                payment.getFeeAmount().amount(),
                payment.getCommissionAmount().amount(),
                payment.getTotalAmount().amount(),
                payment.getState(),
                payment.getBillerTxRef(),
                payment.getFailureReason(),
                payment.getRetryCount(),
                payment.getNextRetryAt(),
                payment.getCallbackDeadline(),
                payment.getOccurredAt(),
                payment.getUpdatedAt()
        );
    }

    public void syncMutableFields(Payment payment, PaymentEntity entity) {
        entity.applyMutableUpdates(
                payment.getHoldId(),
                payment.getState(),
                payment.getBillerTxRef(),
                payment.getFailureReason(),
                payment.getRetryCount(),
                payment.getNextRetryAt(),
                payment.getCallbackDeadline(),
                payment.getUpdatedAt()
        );
    }

    public Payment toDomain(PaymentEntity entity, List<PaymentStateHistoryEntity> historyEntities) {
        List<PaymentTransitionRecord> records = historyEntities.stream()
                .map(h -> new PaymentTransitionRecord(
                        h.getHistoryId(),
                        h.getPreviousState(),
                        h.getNewState(),
                        h.getReason(),
                        h.getChangedAt()
                ))
                .toList();

        return new Payment(
                entity.getPaymentId(),
                entity.getPaymentReference(),
                entity.getIdempotencyKey(),
                entity.getRequestHash(),
                entity.getCustomerId(),
                entity.getInitiatedByUserId(),
                entity.getAgentId(),
                entity.getFundingWalletId(),
                entity.getHoldId(),
                entity.getBillerId(),
                entity.getServiceId(),
                entity.getInquiryId(),
                entity.getPromotionId(),
                entity.getChannel(),
                entity.isCashCollected(),
                entity.getBillerAccountRef(),
                entity.getInputPayload(),
                Money.ofEgp(entity.getPrincipalAmountEgp()),
                Money.ofEgp(entity.getFeeAmountEgp()),
                Money.ofEgp(entity.getCommissionAmountEgp()),
                Money.ofEgp(entity.getTotalAmountEgp()),
                entity.getState(),
                entity.getBillerTxRef(),
                entity.getFailureReason(),
                entity.getRetryCount(),
                entity.getNextRetryAt(),
                entity.getCallbackDeadline(),
                entity.getOccurredAt(),
                entity.getUpdatedAt(),
                records
        );
    }

    public List<PaymentStateHistoryEntity> toNewHistoryEntities(Payment payment) {
        return payment.getHistory().stream()
                .filter(record -> record.historyId() == null)
                .map(record -> new PaymentStateHistoryEntity(
                        payment.getPaymentId(),
                        record.previousState(),
                        record.newState(),
                        record.reason(),
                        record.changedAt()
                ))
                .toList();
    }
}