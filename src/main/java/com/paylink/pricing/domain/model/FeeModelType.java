package com.paylink.pricing.domain.model;

/**
 * The fee model of a service. Values match the CHECK constraint on
 * services.fee_model_type in V3__init_biller_catalog_and_promotions.sql.
 */
public enum FeeModelType {
    FIXED,
    PERCENTAGE_MIN,
    TIERED
}
