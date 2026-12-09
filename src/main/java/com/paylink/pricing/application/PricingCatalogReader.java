package com.paylink.pricing.application;

import com.paylink.pricing.domain.model.ServiceFeeConfig;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What the pricing module needs to READ from other modules' data (the catalog and the limit configs).
 * Kept as an interface so the implementation can later be swapped for a catalog Port
 * without touching PricingService.
 */
public interface PricingCatalogReader {

    /** Fee rules of one active service. Throws IllegalArgumentException if it does not exist for that biller. */
    ServiceFeeConfig loadServiceFeeConfig(UUID billerId, UUID serviceId);

    /** Agent commission rate as a fraction of the fee (0.4000 = 40%). */
    BigDecimal loadAgentCommissionRate();
}
