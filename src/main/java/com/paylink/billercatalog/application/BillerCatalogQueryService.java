package com.paylink.billercatalog.application;

import com.paylink.billercatalog.domain.exception.BillerCatalogException;
import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.repository.BillerRepository;
import com.paylink.billercatalog.domain.repository.BillerServiceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class BillerCatalogQueryService {

    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;

    public BillerCatalogQueryService(BillerRepository billerRepository, BillerServiceRepository serviceRepository) {
        this.billerRepository = billerRepository;
        this.serviceRepository = serviceRepository;
    }

    public List<Biller> listBillers(boolean activeOnly) {
        return billerRepository.findAll(activeOnly);
    }

    public Biller getBiller(UUID billerId) {
        return billerRepository.findById(billerId)
                .orElseThrow(() -> BillerCatalogException.notFound("Biller", billerId));
    }

    public List<BillerService> listServicesForBiller(UUID billerId, boolean activeOnly) {
        getBiller(billerId);
        return serviceRepository.findByBillerId(billerId, activeOnly);
    }

    public BillerService getService(UUID serviceId) {
        return serviceRepository.findById(serviceId)
                .orElseThrow(() -> BillerCatalogException.notFound("Service", serviceId));
    }
}