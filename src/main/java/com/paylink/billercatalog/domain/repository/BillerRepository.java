package com.paylink.billercatalog.domain.repository;

import com.paylink.billercatalog.domain.model.Biller;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BillerRepository {
    Biller save(Biller biller);
    Optional<Biller> findById(UUID billerId);
    Optional<Biller> findByCode(String billerCode);
    List<Biller> findAll(boolean activeOnly);
    boolean existsByCode(String billerCode);
}