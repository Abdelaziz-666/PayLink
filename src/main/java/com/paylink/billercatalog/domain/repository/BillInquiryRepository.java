package com.paylink.billercatalog.domain.repository;

import com.paylink.billercatalog.domain.model.BillInquiry;

import java.util.Optional;
import java.util.UUID;

public interface BillInquiryRepository {
    BillInquiry save(BillInquiry inquiry);
    Optional<BillInquiry> findById(UUID inquiryId);
}