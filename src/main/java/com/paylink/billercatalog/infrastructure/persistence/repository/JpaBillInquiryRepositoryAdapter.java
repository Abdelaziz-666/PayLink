package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.domain.model.BillInquiry;
import com.paylink.billercatalog.domain.repository.BillInquiryRepository;
import com.paylink.billercatalog.infrastructure.persistence.mapper.BillerCatalogMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaBillInquiryRepositoryAdapter implements BillInquiryRepository {

    private final SpringDataBillInquiryRepository jpaRepo;
    private final BillerCatalogMapper mapper;

    public JpaBillInquiryRepositoryAdapter(SpringDataBillInquiryRepository jpaRepo, BillerCatalogMapper mapper) {
        this.jpaRepo = jpaRepo;
        this.mapper = mapper;
    }

    @Override
    public BillInquiry save(BillInquiry inquiry) {
        return mapper.toDomain(jpaRepo.save(mapper.toEntity(inquiry)));
    }

    @Override
    public Optional<BillInquiry> findById(UUID inquiryId) {
        return jpaRepo.findById(inquiryId).map(mapper::toDomain);
    }
}