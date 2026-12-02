-- V8: Add agent float/commission ledger entry types and store payment metadata on refund requests

ALTER TABLE ledger_entries
    DROP CONSTRAINT IF EXISTS ledger_entries_entry_type_check;

ALTER TABLE ledger_entries
    ADD CONSTRAINT ledger_entries_entry_type_check CHECK (entry_type IN (
        'TOPUP_CARD', 'TOPUP_AGENT_CASH', 'HOLD_PLACED', 'HOLD_RELEASED',
        'PAYMENT_DEBIT', 'COMMISSION_CREDIT', 'COMMISSION_REVERSAL',
        'FEE_CREDIT', 'REFUND_CREDIT',
        'FLOAT_TOPUP_DEBIT', 'FLOAT_REPLENISHMENT_CREDIT', 'COMMISSION_SETTLEMENT_DEBIT'
    ));

ALTER TABLE refund_requests
    ADD COLUMN payment_reference VARCHAR(80) NULL,
    ADD COLUMN agent_id UUID NULL REFERENCES agent_profiles(agent_id);