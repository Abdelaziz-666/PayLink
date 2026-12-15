package com.paylink.shared.ports;

import java.util.Optional;
import java.util.UUID;

public interface BillerMetadataPort {

    Optional<BillerMetadata> findById(UUID billerId);

    Optional<BillerMetadata> findByCode(String billerCode);

    record BillerMetadata(
            UUID billerId,
            String billerCode,
            int timeoutSeconds,
            boolean active
    ) {}
}