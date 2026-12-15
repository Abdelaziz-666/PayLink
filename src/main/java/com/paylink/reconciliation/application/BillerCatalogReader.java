package com.paylink.reconciliation.application;

import java.util.Optional;
import java.util.UUID;

public interface BillerCatalogReader {

    record BillerInfo(UUID billerId, String billerCode, String name) {}

    Optional<BillerInfo> findById(UUID billerId);

    Optional<BillerInfo> findByCode(String billerCode);
}
