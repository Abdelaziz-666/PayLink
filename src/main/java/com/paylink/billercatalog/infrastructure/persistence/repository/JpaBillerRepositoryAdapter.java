package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.domain.model.Biller;
import com.paylink.billercatalog.domain.repository.BillerRepository;
import com.paylink.billercatalog.infrastructure.persistence.mapper.BillerCatalogMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaBillerRepositoryAdapter implements BillerRepository {

    private final SpringDataBillerRepository jpaRepo;
    private final BillerCatalogMapper mapper;

    public JpaBillerRepositoryAdapter(SpringDataBillerRepository jpaRepo, BillerCatalogMapper mapper) {
        this.jpaRepo = jpaRepo;
        this.mapper = mapper;
    }

    @Override
    public Biller save(Biller biller) {
        return mapper.toDomain(jpaRepo.save(mapper.toEntity(biller)));
    }

    @Override
    public Optional<Biller> findById(UUID billerId) {
        return jpaRepo.findById(billerId).map(mapper::toDomain);
    }

    @Override
    public Optional<Biller> findByCode(String billerCode) {
        return jpaRepo.findByBillerCodeIgnoreCase(billerCode).map(mapper::toDomain);
    }

    @Override
    public List<Biller> findAll(boolean activeOnly) {
        var entities = activeOnly ? jpaRepo.findAllByActiveTrue() : jpaRepo.findAll();
        return entities.stream().map(mapper::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String billerCode) {
        return jpaRepo.existsByBillerCodeIgnoreCase(billerCode);
    }
}