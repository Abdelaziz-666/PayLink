package com.paylink.payment.domain.exception;

import com.paylink.shared.domain.exception.BaseException;

public class PaymentNotFoundException extends BaseException {

    public PaymentNotFoundException(String paymentReference) {
        super("PAYMENT_NOT_FOUND", "No payment found with reference: " + paymentReference);
    }
}