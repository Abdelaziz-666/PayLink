-- V2: Wallets, Holds, Top-Up Transactions, and Append-Only Ledger

CREATE TABLE wallets (
                         wallet_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                         user_id UUID NULL REFERENCES users(user_id),
                         wallet_type VARCHAR(30) NOT NULL CHECK (wallet_type IN ('CUSTOMER', 'AGENT_FLOAT', 'AGENT_COMMISSION', 'PLATFORM_REVENUE')),
                         currency CHAR(3) NOT NULL DEFAULT 'EGP' CHECK (currency = 'EGP'),
                         total_balance_egp NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (total_balance_egp >= 0),
                         held_balance_egp NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (held_balance_egp >= 0),
                         status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'FROZEN')),
                         version BIGINT NOT NULL DEFAULT 0,
                         created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                         CONSTRAINT chk_wallet_held_not_exceed_total CHECK (held_balance_egp <= total_balance_egp)
);

CREATE UNIQUE INDEX uq_platform_revenue_wallet ON wallets (wallet_type) WHERE wallet_type = 'PLATFORM_REVENUE';
CREATE INDEX idx_wallets_user_id ON wallets (user_id);

CREATE TABLE holds (
                       hold_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                       wallet_id UUID NOT NULL REFERENCES wallets(wallet_id),
                       amount_egp NUMERIC(14, 2) NOT NULL CHECK (amount_egp > 0),
                       status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'CAPTURED', 'RELEASED')),
                       placed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_holds_wallet_id ON holds (wallet_id);

CREATE TABLE top_up_transactions (
                                     top_up_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                     wallet_id UUID NOT NULL REFERENCES wallets(wallet_id),
                                     initiated_by_user_id UUID NOT NULL REFERENCES users(user_id),
                                     funding_channel VARCHAR(30) NOT NULL CHECK (funding_channel IN ('BANK_CARD', 'BANK_TRANSFER', 'AGENT_CASH')),
                                     amount_egp NUMERIC(14, 2) NOT NULL CHECK (amount_egp > 0),
                                     external_reference VARCHAR(120) NOT NULL UNIQUE,
                                     status VARCHAR(20) NOT NULL CHECK (status IN ('COMPLETED', 'FAILED')),
                                     created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE ledger_entries (
                                entry_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                wallet_id UUID NOT NULL REFERENCES wallets(wallet_id),
                                payment_id UUID NULL,
                                top_up_id UUID NULL REFERENCES top_up_transactions(top_up_id),
                                refund_id UUID NULL,
                                entry_type VARCHAR(30) NOT NULL CHECK (entry_type IN (
                                                                                      'TOPUP_CARD', 'TOPUP_AGENT_CASH', 'HOLD_PLACED', 'HOLD_RELEASED',
                                                                                      'PAYMENT_DEBIT', 'COMMISSION_CREDIT', 'COMMISSION_REVERSAL',
                                                                                      'FEE_CREDIT', 'REFUND_CREDIT'
                                    )),
                                amount_egp NUMERIC(14, 2) NOT NULL CHECK (amount_egp > 0),
                                reference VARCHAR(120) NOT NULL,
                                idempotency_key VARCHAR(120) NULL,
                                description TEXT NOT NULL,
                                occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_ledger_idempotency_key ON ledger_entries (idempotency_key) WHERE idempotency_key IS NOT NULL;
CREATE INDEX idx_ledger_wallet_occurred ON ledger_entries (wallet_id, occurred_at DESC);