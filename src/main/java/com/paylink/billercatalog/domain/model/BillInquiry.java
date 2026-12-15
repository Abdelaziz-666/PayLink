package com.paylink.billercatalog.domain.model;

import com.paylink.billercatalog.domain.enums.CatalogEnums.InquiryStatus;
import com.paylink.shared.domain.vo.Money;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record BillInquiry(
        UUID inquiryId,
        UUID serviceId,
        UUID initiatedByUserId,
        String billerAccountRef,
        Map<String, String> inputPayload,
        String billerInquiryRef,
        Money dueAmount,
        InquiryStatus status,
        Instant createdAt
) {
    public BillInquiry {
        Objects.requireNonNull(serviceId, "serviceId is required");
        Objects.requireNonNull(initiatedByUserId, "initiatedByUserId is required");
        Objects.requireNonNull(billerAccountRef, "billerAccountRef is required");
        Objects.requireNonNull(status, "status is required");
        inquiryId = inquiryId != null ? inquiryId : UUID.randomUUID();
        inputPayload = inputPayload != null ? Map.copyOf(inputPayload) : Map.of();
        createdAt = createdAt != null ? createdAt : Instant.now();
    }

    public static BillInquiry success(
            UUID serviceId,
            UUID initiatedByUserId,
            String billerAccountRef,
            Map<String, String> inputPayload,
            String billerInquiryRef,
            Money dueAmount
    ) {
        return new BillInquiry(
                UUID.randomUUID(), serviceId, initiatedByUserId,
                billerAccountRef, inputPayload, billerInquiryRef,
                dueAmount, InquiryStatus.SUCCESS, Instant.now()
        );
    }

    public static BillInquiry failed(
            UUID serviceId,
            UUID initiatedByUserId,
            String billerAccountRef,
            Map<String, String> inputPayload
    ) {
        return new BillInquiry(
                UUID.randomUUID(), serviceId, initiatedByUserId,
                billerAccountRef, inputPayload, null,
                null, InquiryStatus.FAILED, Instant.now()
        );
    }
}