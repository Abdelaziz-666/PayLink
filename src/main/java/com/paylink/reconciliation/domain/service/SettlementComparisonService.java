package com.paylink.reconciliation.domain.service;

import com.paylink.reconciliation.domain.enums.DiscrepancyType;
import com.paylink.reconciliation.domain.enums.ReconciliationItemStatus;
import com.paylink.reconciliation.domain.enums.ReconciliationReportStatus;
import com.paylink.reconciliation.domain.model.ParsedSettlementFile;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.ComparisonResult;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.DiscrepancyItemDraft;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.UnknownResolutionAction;
import com.paylink.reconciliation.domain.model.ReconciliationDomainModels.UnknownResolutionAction.ResolutionOutcome;
import com.paylink.reconciliation.domain.model.SettlementRecord;
import com.paylink.shared.domain.enums.SharedEnums.PaymentStatus;
import com.paylink.shared.domain.vo.Money;
import com.paylink.shared.ports.PaymentReconciliationPort.PaymentSnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Pure domain service comparing a parsed biller settlement file against PayLink payments.
 */
public class SettlementComparisonService {

    public ComparisonResult compare(
            ParsedSettlementFile file,
            List<PaymentSnapshot> paylinkPayments,
            Instant windowStartInclusive,
            Instant windowEndExclusive,
            Instant reconciledAt
    ) {
        Objects.requireNonNull(file, "file is required");
        Objects.requireNonNull(windowStartInclusive, "windowStartInclusive is required");
        Objects.requireNonNull(windowEndExclusive, "windowEndExclusive is required");
        Instant timestamp = reconciledAt != null ? reconciledAt : Instant.now();

        List<PaymentSnapshot> payments = paylinkPayments != null ? paylinkPayments : List.of();
        Map<String, PaymentSnapshot> byPaymentRef = new HashMap<>();
        Map<String, PaymentSnapshot> byBillerTxRef = new HashMap<>();
        for (PaymentSnapshot p : payments) {
            byPaymentRef.put(p.paymentReference(), p);
            if (p.billerTxRef() != null && !p.billerTxRef().isBlank()) {
                byBillerTxRef.put(p.billerTxRef().trim(), p);
            }
        }

        Set<UUID> matchedPaymentIds = new HashSet<>();
        Set<String> seenFileRefs = new HashSet<>();
        List<UnknownResolutionAction> unknownResolutions = new ArrayList<>();
        List<DiscrepancyItemDraft> items = new ArrayList<>();

        int matchedCount = 0;
        int mismatchedCount = 0;
        int resolvedUnknownCount = 0;
        int paylinkRecordCount = 0;
        Money paylinkTotalAmount = Money.zero();

        for (SettlementRecord record : file.records()) {
            if (!seenFileRefs.add(record.externalReference())) {
                mismatchedCount++;
                items.add(new DiscrepancyItemDraft(
                        null,
                        record.externalReference(),
                        DiscrepancyType.STATUS_MISMATCH,
                        record.amount(),
                        null,
                        ReconciliationItemStatus.MISMATCHED,
                        "Duplicate external reference in settlement file",
                        null
                ));
                continue;
            }

            PaymentSnapshot payment = resolvePayment(record, byPaymentRef, byBillerTxRef);
            if (payment == null) {
                mismatchedCount++;
                items.add(new DiscrepancyItemDraft(
                        null,
                        record.externalReference(),
                        DiscrepancyType.MISSING_IN_PAYLINK,
                        record.amount(),
                        null,
                        ReconciliationItemStatus.MISMATCHED,
                        "Settlement record has no matching payment in PayLink",
                        null
                ));
                continue;
            }

            matchedPaymentIds.add(payment.paymentId());
            boolean amountsMatch = payment.principalAmount().amount().compareTo(record.amount().amount()) == 0;

            if (payment.status() == PaymentStatus.COMPLETED) {
                paylinkRecordCount++;
                paylinkTotalAmount = paylinkTotalAmount.add(payment.principalAmount());

                if (!record.isSettledInFile()) {
                    mismatchedCount++;
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            record.externalReference(),
                            DiscrepancyType.STATUS_MISMATCH,
                            record.amount(),
                            payment.principalAmount(),
                            ReconciliationItemStatus.PENDING_REVIEW,
                            "Payment is COMPLETED in PayLink but marked " + record.recordStatus() + " in settlement file",
                            null
                    ));
                } else if (!amountsMatch) {
                    mismatchedCount++;
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            record.externalReference(),
                            DiscrepancyType.AMOUNT_MISMATCH,
                            record.amount(),
                            payment.principalAmount(),
                            ReconciliationItemStatus.MISMATCHED,
                            "Settlement amount " + record.amount().amount()
                                    + " EGP differs from PayLink principal " + payment.principalAmount().amount() + " EGP",
                            null
                    ));
                } else {
                    matchedCount++;
                }
            } else if (payment.status() == PaymentStatus.UNKNOWN) {
                if (!file.complete()) {
                    mismatchedCount++;
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            record.externalReference(),
                            DiscrepancyType.STATUS_MISMATCH,
                            record.amount(),
                            payment.principalAmount(),
                            ReconciliationItemStatus.PENDING_REVIEW,
                            "Settlement file is incomplete; UNKNOWN payment left unresolved for manual review",
                            null
                    ));
                } else if (!record.isSettledInFile()) {
                    resolvedUnknownCount++;
                    String reason = "UNKNOWN payment reported as " + record.recordStatus()
                            + " in settlement file; transitioned to FAILED and released hold";
                    unknownResolutions.add(new UnknownResolutionAction(
                            payment.paymentId(),
                            payment.paymentReference(),
                            record.billerTxRef(),
                            ResolutionOutcome.FAIL_AND_RELEASE,
                            reason
                    ));
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            record.externalReference(),
                            DiscrepancyType.STATUS_MISMATCH,
                            record.amount(),
                            payment.principalAmount(),
                            ReconciliationItemStatus.RESOLVED,
                            reason,
                            timestamp
                    ));
                } else if (!amountsMatch) {
                    mismatchedCount++;
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            record.externalReference(),
                            DiscrepancyType.AMOUNT_MISMATCH,
                            record.amount(),
                            payment.principalAmount(),
                            ReconciliationItemStatus.PENDING_REVIEW,
                            "UNKNOWN payment found in settlement file with mismatched amount ("
                                    + record.amount().amount() + " vs " + payment.principalAmount().amount() + " EGP)",
                            null
                    ));
                } else {
                    resolvedUnknownCount++;
                    paylinkRecordCount++;
                    paylinkTotalAmount = paylinkTotalAmount.add(payment.principalAmount());
                    String reason = "UNKNOWN payment confirmed in daily settlement file; transitioned to COMPLETED";
                    unknownResolutions.add(new UnknownResolutionAction(
                            payment.paymentId(),
                            payment.paymentReference(),
                            record.billerTxRef() != null ? record.billerTxRef() : record.externalReference(),
                            ResolutionOutcome.COMPLETE,
                            reason
                    ));
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            record.externalReference(),
                            DiscrepancyType.STATUS_MISMATCH,
                            record.amount(),
                            payment.principalAmount(),
                            ReconciliationItemStatus.RESOLVED,
                            reason,
                            timestamp
                    ));
                }
            } else if (payment.status() == PaymentStatus.FAILED
                    || payment.status() == PaymentStatus.REFUNDED
                    || payment.status() == PaymentStatus.REJECTED) {
                // HC-07 / US #26 Scenario 4: Never transition FAILED/REFUNDED/REJECTED -> COMPLETED.
                mismatchedCount++;
                items.add(new DiscrepancyItemDraft(
                        payment.paymentId(),
                        record.externalReference(),
                        DiscrepancyType.STATUS_MISMATCH,
                        record.amount(),
                        payment.principalAmount(),
                        ReconciliationItemStatus.PENDING_REVIEW,
                        "Payment is " + payment.status() + " in PayLink but appears in biller settlement file",
                        null
                ));
            } else {
                // INITIATED, FUNDS_HELD, SENT_TO_BILLER
                mismatchedCount++;
                items.add(new DiscrepancyItemDraft(
                        payment.paymentId(),
                        record.externalReference(),
                        DiscrepancyType.STATUS_MISMATCH,
                        record.amount(),
                        payment.principalAmount(),
                        ReconciliationItemStatus.PENDING_REVIEW,
                        "Payment is in state " + payment.status() + " in PayLink but appears in biller settlement file",
                        null
                ));
            }
        }

        // Check PayLink payments inside the settlement date window that were absent from the settlement file
        for (PaymentSnapshot payment : payments) {
            if (matchedPaymentIds.contains(payment.paymentId())) {
                continue;
            }
            boolean inWindow = !payment.occurredAt().isBefore(windowStartInclusive)
                    && payment.occurredAt().isBefore(windowEndExclusive);
            if (!inWindow) {
                continue;
            }

            if (payment.status() == PaymentStatus.COMPLETED) {
                paylinkRecordCount++;
                paylinkTotalAmount = paylinkTotalAmount.add(payment.principalAmount());
                mismatchedCount++;
                items.add(new DiscrepancyItemDraft(
                        payment.paymentId(),
                        payment.paymentReference(),
                        DiscrepancyType.MISSING_IN_BILLER,
                        null,
                        payment.principalAmount(),
                        ReconciliationItemStatus.MISMATCHED,
                        "Payment is COMPLETED in PayLink but missing from biller settlement file",
                        null
                ));
            } else if (payment.status() == PaymentStatus.UNKNOWN) {
                if (file.complete()) {
                    resolvedUnknownCount++;
                    String reason = "UNKNOWN payment absent from complete daily settlement file; transitioned to FAILED and released hold";
                    unknownResolutions.add(new UnknownResolutionAction(
                            payment.paymentId(),
                            payment.paymentReference(),
                            null,
                            ResolutionOutcome.FAIL_AND_RELEASE,
                            reason
                    ));
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            payment.paymentReference(),
                            DiscrepancyType.STATUS_MISMATCH,
                            null,
                            payment.principalAmount(),
                            ReconciliationItemStatus.RESOLVED,
                            reason,
                            timestamp
                    ));
                } else {
                    mismatchedCount++;
                    items.add(new DiscrepancyItemDraft(
                            payment.paymentId(),
                            payment.paymentReference(),
                            DiscrepancyType.MISSING_IN_BILLER,
                            null,
                            payment.principalAmount(),
                            ReconciliationItemStatus.PENDING_REVIEW,
                            "UNKNOWN payment absent from incomplete settlement file; funds remain held",
                            null
                    ));
                }
            }
        }

        ReconciliationReportStatus status = (mismatchedCount == 0 && file.complete())
                ? ReconciliationReportStatus.BALANCED
                : ReconciliationReportStatus.DISCREPANCY_FOUND;

        return new ComparisonResult(
                file.records().size(),
                file.totalAmount(),
                paylinkRecordCount,
                paylinkTotalAmount,
                matchedCount,
                mismatchedCount,
                resolvedUnknownCount,
                status,
                List.copyOf(unknownResolutions),
                List.copyOf(items)
        );
    }

    private PaymentSnapshot resolvePayment(
            SettlementRecord record,
            Map<String, PaymentSnapshot> byPaymentRef,
            Map<String, PaymentSnapshot> byBillerTxRef
    ) {
        PaymentSnapshot found = byPaymentRef.get(record.externalReference());
        if (found != null) {
            return found;
        }
        found = byBillerTxRef.get(record.externalReference());
        if (found != null) {
            return found;
        }
        if (record.billerTxRef() != null) {
            found = byBillerTxRef.get(record.billerTxRef());
            if (found != null) {
                return found;
            }
            return byPaymentRef.get(record.billerTxRef());
        }
        return null;
    }
}
