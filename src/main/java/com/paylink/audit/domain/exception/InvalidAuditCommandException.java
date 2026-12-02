package com.paylink.audit.domain.exception;

import com.paylink.shared.domain.exception.BaseException;

public class InvalidAuditCommandException extends BaseException {

    public InvalidAuditCommandException(String message) {
        super("INVALID_AUDIT_COMMAND", message);
    }
}