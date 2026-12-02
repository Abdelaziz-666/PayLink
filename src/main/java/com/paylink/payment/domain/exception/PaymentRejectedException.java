package com.paylink.payment.domain.exception;

import com.paylink.shared.domain.exception.BaseException;

public class PaymentRejectedException extends BaseException {

    public PaymentRejectedException(String reason) {
        super("PAYMENT_REJECTED", reason);
    }
}