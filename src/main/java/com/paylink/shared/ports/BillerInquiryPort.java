package com.paylink.shared.ports;

import com.paylink.shared.domain.vo.Money;
import java.util.Map;
import java.util.UUID;

public interface BillerInquiryPort {

    BillerInquiryResult inquireBill(BillerInquiryCommand command);

    record BillerInquiryCommand(
            UUID billerId,
            String billerCode,
            String serviceCode,
            String billerAccountRef,
            Map<String, String> inputPayload
    ) {}

    record BillerInquiryResult(
            boolean success,
            String billerInquiryRef,
            Money dueAmount,
            String errorCode,
            String errorMessage
    ) {}
}