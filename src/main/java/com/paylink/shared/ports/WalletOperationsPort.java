package com.paylink.shared.ports;
import com.paylink.shared.domain.vo.Money;
import java.util.UUID;

public interface WalletOperationsPort {

    UUID getActiveCustomerWalletId(UUID customerId);

    UUID getActiveAgentFloatWalletId(UUID agentId);

    UUID placeHold(UUID walletId, Money totalAmount, String paymentReference, String idempotencyKey);


    void captureHold(
            UUID holdId,
            UUID paymentId,
            Money principalAmount,
            Money feeAmount,
            UUID agentId,
            Money commissionAmount,
            String paymentReference
    );


    void releaseHold(UUID holdId, UUID paymentId, String paymentReference);
}