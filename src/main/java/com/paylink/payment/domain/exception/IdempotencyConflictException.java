package com.paylink.payment.domain.exception;

import com.paylink.shared.domain.exception.BaseException;

public class IdempotencyConflictException extends BaseException {

    public IdempotencyConflictException(String idempotencyKey) {
        super(
                "IDEMPOTENCY_CONFLICT",
                "Idempotency key '" + idempotencyKey + "' was already used with a different payment payload"
        );
    }
}