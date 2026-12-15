package com.paylink.billerintegration.infrastructure.persistence.repository;

import com.paylink.billerintegration.domain.model.BillerCallbackRecord;
import com.paylink.billerintegration.domain.repository.BillerCallbackRepository;
import com.paylink.billerintegration.infrastructure.persistence.entity.BillerCallbackEntity;
import org.springframework.stereotype.Repository;

@Repository
public class JpaBillerCallbackRepositoryAdapter implements BillerCallbackRepository {

    private final SpringDataBillerCallbackRepository jpaRepo;

    public JpaBillerCallbackRepositoryAdapter(SpringDataBillerCallbackRepository jpaRepo) {
        this.jpaRepo = jpaRepo;
    }

    @Override
    public boolean existsByExternalEventId(String externalEventId) {
        return jpaRepo.existsByExternalEventId(externalEventId);
    }

    @Override
    public BillerCallbackRecord save(BillerCallbackRecord r) {
        BillerCallbackEntity saved = jpaRepo.save(new BillerCallbackEntity(
                r.callbackId(), r.paymentId(), r.billerId(), r.paymentReference(),
                r.externalEventId(), r.payloadHash(), r.rawPayload(),
                r.status(), r.receivedAt(), r.processedAt()
        ));
        return new BillerCallbackRecord(
                saved.getCallbackId(), saved.getPaymentId(), saved.getBillerId(),
                saved.getPaymentReference(), saved.getExternalEventId(), saved.getPayloadHash(),
                saved.getRawPayload(), saved.getStatus(), saved.getReceivedAt(), saved.getProcessedAt()
        );
    }
}