package com.paylink.billercatalog.domain.repository;

import com.paylink.billercatalog.domain.model.BillerService;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillerServiceRepository {
    BillerService save(BillerService service);
    Optional<BillerService> findById(UUID serviceId);
    Optional<BillerService> findByCode(String serviceCode);
    List<BillerService> findByBillerId(UUID billerId, boolean activeOnly);
    boolean existsByCode(String serviceCode);
}