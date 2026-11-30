package com.paylink.shared.ports;

import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import java.util.Optional;
import java.util.UUID;

public interface PaymentLookupPort {

    Optional<PaymentSummary> findByReference(String paymentReference);

    record PaymentSummary(
            UUID paymentId,
            String paymentReference,
            UUID customerId,
            UUID agentId,
            PaymentStatus status,
            Money principalAmount,
            Money commissionAmount
    ) {}
}