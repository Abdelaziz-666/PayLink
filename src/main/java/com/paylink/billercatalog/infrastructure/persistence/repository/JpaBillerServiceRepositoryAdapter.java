package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.domain.model.BillerService;
import com.paylink.billercatalog.domain.repository.BillerServiceRepository;
import com.paylink.billercatalog.infrastructure.persistence.mapper.BillerCatalogMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaBillerServiceRepositoryAdapter implements BillerServiceRepository {

    private final SpringDataServiceRepository jpaRepo;
    private final BillerCatalogMapper mapper;

    public JpaBillerServiceRepositoryAdapter(SpringDataServiceRepository jpaRepo, BillerCatalogMapper mapper) {
        this.jpaRepo = jpaRepo;
        this.mapper = mapper;
    }

    @Override
    public BillerService save(BillerService service) {
        return mapper.toDomain(jpaRepo.save(mapper.toEntity(service)));
    }

    @Override
    public Optional<BillerService> findById(UUID serviceId) {
        return jpaRepo.findById(serviceId).map(mapper::toDomain);
    }

    @Override
    public Optional<BillerService> findByCode(String serviceCode) {
        return jpaRepo.findByServiceCodeIgnoreCase(serviceCode).map(mapper::toDomain);
    }

    @Override
    public List<BillerService> findByBillerId(UUID billerId, boolean activeOnly) {
        var entities = activeOnly
                ? jpaRepo.findAllByBillerIdAndActiveTrue(billerId)
                : jpaRepo.findAllByBillerId(billerId);
        return entities.stream().map(mapper::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String serviceCode) {
        return jpaRepo.existsByServiceCodeIgnoreCase(serviceCode);
    }
}