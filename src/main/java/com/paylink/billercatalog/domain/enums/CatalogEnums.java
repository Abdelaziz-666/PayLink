package com.paylink.billercatalog.domain.enums;

public interface CatalogEnums {

    enum BillerProtocol {
        REST_JSON, SOAP_XML, BATCH_CSV
    }

    enum ResponseMode {
        IMMEDIATE, ASYNCHRONOUS, BATCH
    }

    enum FeeModelType {
        FIXED, PERCENTAGE_MIN, TIERED
    }

    enum FieldDataType {
        STRING, NUMERIC, PHONE
    }

    enum InquiryStatus {
        SUCCESS, FAILED
    }
}