package com.paylink.payment.domain.exception;

import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.exception.BaseException;

public class InvalidPaymentTransitionException extends BaseException {

    public InvalidPaymentTransitionException(PaymentStatus from, PaymentStatus to) {
        super(
                "INVALID_PAYMENT_TRANSITION",
                "Illegal payment state transition from " + from + " to " + to
        );
    }
}