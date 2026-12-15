package com.paylink.billercatalog.application;

import com.paylink.billercatalog.domain.repository.BillerRepository;
import com.paylink.shared.ports.BillerMetadataPort;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class BillerMetadataPortAdapter implements BillerMetadataPort {

    private final BillerRepository billerRepository;

    public BillerMetadataPortAdapter(BillerRepository billerRepository) {
        this.billerRepository = billerRepository;
    }

    @Override
    public Optional<BillerMetadata> findById(UUID billerId) {
        return billerRepository.findById(billerId)
                .map(b -> new BillerMetadata(b.getBillerId(), b.getBillerCode(), b.getTimeoutSeconds(), b.isActive()));
    }

    @Override
    public Optional<BillerMetadata> findByCode(String billerCode) {
        return billerRepository.findByCode(billerCode)
                .map(b -> new BillerMetadata(b.getBillerId(), b.getBillerCode(), b.getTimeoutSeconds(), b.isActive()));
    }
}