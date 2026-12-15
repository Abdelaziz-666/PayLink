package com.paylink.billerintegration.application;

import com.paylink.billerintegration.domain.exception.BillerIntegrationException;
import com.paylink.billerintegration.domain.model.BillerCallbackRecord;
import com.paylink.billerintegration.domain.model.BillerCallbackRecord.CallbackStatus;
import com.paylink.billerintegration.domain.repository.BillerCallbackRepository;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.event.DomainEvent;
import com.paylink.shared.ports.BillerMetadataPort;
import com.paylink.shared.ports.PaymentLookupPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
public class BillerCallbackService {

    private static final Logger log = LoggerFactory.getLogger(BillerCallbackService.class);

    private final BillerCallbackRepository callbackRepository;
    private final BillerMetadataPort billerMetadataPort;
    private final ObjectProvider<PaymentLookupPort> paymentLookupPortProvider;
    private final ApplicationEventPublisher eventPublisher;

    public BillerCallbackService(
            BillerCallbackRepository callbackRepository,
            BillerMetadataPort billerMetadataPort,
            ObjectProvider<PaymentLookupPort> paymentLookupPortProvider,
            ApplicationEventPublisher eventPublisher
    ) {
        this.callbackRepository = callbackRepository;
        this.billerMetadataPort = billerMetadataPort;
        this.paymentLookupPortProvider = paymentLookupPortProvider;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CallbackOutcome handleAsyncCallback(
            String billerCode,
            String externalEventId,
            String paymentReference,
            String providerRef,
            String rawStatus,
            String reason
    ) {
        // Hard Case #6: Idempotent callback check
        if (callbackRepository.existsByExternalEventId(externalEventId)) {
            log.warn("Duplicate callback ignored for biller={}, externalEventId={}, paymentRef={}",
                    billerCode, externalEventId, paymentReference);
            return new CallbackOutcome(true, "DUPLICATE", "Callback already processed and ignored");
        }

        var billerMeta = billerMetadataPort.findByCode(billerCode)
                .orElseThrow(() -> BillerIntegrationException.unsupportedBiller(billerCode));

        UUID paymentId = null;
        PaymentLookupPort lookupPort = paymentLookupPortProvider.getIfAvailable();
        if (lookupPort != null) {
            paymentId = lookupPort.findByReference(paymentReference)
                    .map(PaymentLookupPort.PaymentSummary::paymentId)
                    .orElse(null);
        }

        PaymentStatus resolvedStatus = "SUCCESS".equalsIgnoreCase(rawStatus)
                ? PaymentStatus.COMPLETED
                : PaymentStatus.FAILED;

        Map<String, Object> rawPayload = Map.of(
                "eventId", externalEventId,
                "paymentReference", paymentReference,
                "providerRef", providerRef != null ? providerRef : "",
                "status", rawStatus,
                "reason", reason != null ? reason : ""
        );

        Instant now = Instant.now();
        callbackRepository.save(new BillerCallbackRecord(
                UUID.randomUUID(), paymentId, billerMeta.billerId(),
                paymentReference, externalEventId, sha256(rawPayload.toString()),
                rawPayload, CallbackStatus.PROCESSED, now, now
        ));

        eventPublisher.publishEvent(new DomainEvent.ExternalPaymentResolutionEvent(
                paymentId, paymentReference, resolvedStatus, providerRef,
                reason != null ? reason : "Resolved via " + billerCode + " callback",
                now
        ));

        log.info("Processed callback externalEventId={} for paymentRef={} -> {}",
                externalEventId, paymentReference, resolvedStatus);
        return new CallbackOutcome(false, "PROCESSED", "Callback processed");
    }

    private static String sha256(String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public record CallbackOutcome(boolean duplicate, String status, String message) {}
}