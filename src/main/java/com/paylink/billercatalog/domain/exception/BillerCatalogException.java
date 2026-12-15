package com.paylink.billercatalog.domain.exception;

import com.paylink.shared.domain.exception.BaseException;

public class BillerCatalogException extends BaseException {

    public BillerCatalogException(String errorCode, String message) {
        super(errorCode, message);
    }

    public static BillerCatalogException notFound(String resource, Object id) {
        return new BillerCatalogException("CATALOG_NOT_FOUND", resource + " not found: " + id);
    }

    public static BillerCatalogException duplicateCode(String resource, String code) {
        return new BillerCatalogException("CATALOG_DUPLICATE", resource + " code already exists: " + code);
    }

    public static BillerCatalogException invalidInput(String message) {
        return new BillerCatalogException("CATALOG_INVALID_INPUT", message);
    }

    public static BillerCatalogException inactive(String resource, String code) {
        return new BillerCatalogException("CATALOG_INACTIVE", resource + " is currently disabled: " + code);
    }
}