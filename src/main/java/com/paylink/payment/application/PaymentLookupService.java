package com.paylink.payment.application;

import com.paylink.payment.infrastructure.persistence.PaymentJpaRepository;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentLookupPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class PaymentLookupService implements PaymentLookupPort {

    private final PaymentJpaRepository paymentRepository;

    public PaymentLookupService(PaymentJpaRepository paymentRepository) {
        this.paymentRepository = paymentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentSummary> findByReference(String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank()) {
            return Optional.empty();
        }
        return paymentRepository.findByPaymentReference(paymentReference.trim())
                .map(entity -> new PaymentSummary(
                        entity.getPaymentId(),
                        entity.getPaymentReference(),
                        entity.getCustomerId(),
                        entity.getAgentId(),
                        entity.getState(),
                        Money.ofEgp(entity.getPrincipalAmountEgp()),
                        Money.ofEgp(entity.getCommissionAmountEgp())
                ));
    }
}