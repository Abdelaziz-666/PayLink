package com.paylink.billercatalog.infrastructure.persistence.repository;

import com.paylink.billercatalog.infrastructure.persistence.entity.BillInquiryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface SpringDataBillInquiryRepository extends JpaRepository<BillInquiryEntity, UUID> {}