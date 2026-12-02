package com.paylink.shared.domain.enums;

public interface SharedEnums {

    enum PaymentStatus {
        INITIATED, FUNDS_HELD, REJECTED, SENT_TO_BILLER, COMPLETED, FAILED, UNKNOWN, REFUNDED
    }

    enum PaymentChannel {
        APP, AGENT_TERMINAL
    }

    enum WalletType {
        CUSTOMER, AGENT_FLOAT, AGENT_COMMISSION, PLATFORM_REVENUE
    }

    enum LedgerEntryType {
        TOPUP_CARD, TOPUP_AGENT_CASH, HOLD_PLACED, HOLD_RELEASED,
        PAYMENT_DEBIT, COMMISSION_CREDIT, COMMISSION_REVERSAL, FEE_CREDIT, REFUND_CREDIT,
        FLOAT_TOPUP_DEBIT, FLOAT_REPLENISHMENT_CREDIT, COMMISSION_SETTLEMENT_DEBIT
    }

    enum BillerCategory {
        ELECTRICITY, WATER, MOBILE_TOPUP, INTERNET
    }

    enum UserRole {
        CUSTOMER, AGENT, SUPPORT, ADMIN
    }

    enum VerificationLevel {
        BASIC, VERIFIED
    }
}