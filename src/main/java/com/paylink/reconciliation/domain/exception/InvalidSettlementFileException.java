package com.paylink.reconciliation.domain.exception;

public class InvalidSettlementFileException extends RuntimeException {

    public InvalidSettlementFileException(String message) {
        super(message);
    }

    public InvalidSettlementFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
