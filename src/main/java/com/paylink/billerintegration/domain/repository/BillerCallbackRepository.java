package com.paylink.billerintegration.domain.repository;

import com.paylink.billerintegration.domain.model.BillerCallbackRecord;

public interface BillerCallbackRepository {
    boolean existsByExternalEventId(String externalEventId);
    BillerCallbackRecord save(BillerCallbackRecord record);
}