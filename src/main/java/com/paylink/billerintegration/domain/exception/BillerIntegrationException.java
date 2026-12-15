package com.paylink.billerintegration.domain.exception;

import com.paylink.shared.domain.exception.BaseException;

public class BillerIntegrationException extends BaseException {

    public BillerIntegrationException(String errorCode, String message) {
        super(errorCode, message);
    }

    public static BillerIntegrationException unsupportedBiller(String billerCode) {
        return new BillerIntegrationException("BILLER_ADAPTER_NOT_FOUND", "No adapter registered for biller: " + billerCode);
    }

    public static BillerIntegrationException billerInactive(String billerCode) {
        return new BillerIntegrationException("BILLER_INACTIVE", "Biller is disabled: " + billerCode);
    }
}