-- V4: Core Payments, State History, Biller Interactions, Callbacks, and Refunds

CREATE TABLE payments (
                          payment_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                          payment_reference VARCHAR(80) NOT NULL UNIQUE,
                          idempotency_key VARCHAR(120) NOT NULL UNIQUE,
                          request_hash VARCHAR(128) NOT NULL,
                          customer_id UUID NULL REFERENCES customer_profiles(customer_id),
                          initiated_by_user_id UUID NOT NULL REFERENCES users(user_id),
                          agent_id UUID NULL REFERENCES agent_profiles(agent_id),
                          funding_wallet_id UUID NULL REFERENCES wallets(wallet_id),
                          hold_id UUID NULL UNIQUE REFERENCES holds(hold_id),
                          biller_id UUID NOT NULL REFERENCES billers(biller_id),
                          service_id UUID NOT NULL REFERENCES services(service_id),
                          inquiry_id UUID NULL REFERENCES bill_inquiries(inquiry_id),
                          promotion_id UUID NULL REFERENCES promotions(promotion_id),
                          channel VARCHAR(30) NOT NULL CHECK (channel IN ('APP', 'AGENT_TERMINAL')),
                          is_cash_collected BOOLEAN NOT NULL DEFAULT FALSE,
                          biller_account_ref VARCHAR(100) NOT NULL,
                          input_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
                          principal_amount_egp NUMERIC(14, 2) NOT NULL CHECK (principal_amount_egp > 0),
                          fee_amount_egp NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (fee_amount_egp >= 0),
                          commission_amount_egp NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (commission_amount_egp >= 0),
                          total_amount_egp NUMERIC(14, 2) NOT NULL CHECK (total_amount_egp > 0),
                          state VARCHAR(30) NOT NULL CHECK (state IN (
                                                                      'INITIATED', 'FUNDS_HELD', 'REJECTED', 'SENT_TO_BILLER',
                                                                      'COMPLETED', 'FAILED', 'UNKNOWN', 'REFUNDED'
                              )),
                          biller_tx_ref VARCHAR(120) NULL,
                          failure_reason TEXT NULL,
                          retry_count INT NOT NULL DEFAULT 0 CHECK (retry_count >= 0),
                          next_retry_at TIMESTAMP WITH TIME ZONE NULL,
                          callback_deadline TIMESTAMP WITH TIME ZONE NULL,
                          version BIGINT NOT NULL DEFAULT 0,
                          occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                          updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payments_customer_occurred ON payments (customer_id, occurred_at DESC);
CREATE INDEX idx_payments_state_retry ON payments (state, next_retry_at);
CREATE INDEX idx_payments_biller_occurred ON payments (biller_id, occurred_at);

CREATE TABLE payment_state_history (
                                       history_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                       payment_id UUID NOT NULL REFERENCES payments(payment_id) ON DELETE CASCADE,
                                       previous_state VARCHAR(30) NULL,
                                       new_state VARCHAR(30) NOT NULL,
                                       reason TEXT NOT NULL,
                                       changed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_payment_state_history_payment ON payment_state_history (payment_id, changed_at);

CREATE TABLE biller_interactions (
                                     interaction_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                     payment_id UUID NOT NULL REFERENCES payments(payment_id) ON DELETE CASCADE,
                                     attempt_number INT NOT NULL CHECK (attempt_number >= 1),
                                     interaction_type VARCHAR(30) NOT NULL CHECK (interaction_type IN ('INITIAL_DISPATCH', 'UNKNOWN_REQUERY')),
                                     request_reference VARCHAR(120) NOT NULL UNIQUE,
                                     response_code VARCHAR(40) NULL,
                                     response_message TEXT NULL,
                                     external_reference VARCHAR(120) NULL,
                                     outcome VARCHAR(20) NOT NULL CHECK (outcome IN ('SUCCESS', 'FAILURE', 'TIMEOUT', 'UNKNOWN')),
                                     sent_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                                     responded_at TIMESTAMP WITH TIME ZONE NULL
);

CREATE INDEX idx_biller_interactions_payment ON biller_interactions (payment_id, attempt_number);

CREATE TABLE biller_callbacks (
                                  callback_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                  payment_id UUID NULL REFERENCES payments(payment_id),
                                  biller_id UUID NOT NULL REFERENCES billers(biller_id),
                                  payment_reference VARCHAR(80) NOT NULL,
                                  external_event_id VARCHAR(120) NOT NULL UNIQUE,
                                  payload_hash VARCHAR(128) NOT NULL,
                                  raw_payload JSONB NOT NULL,
                                  status VARCHAR(20) NOT NULL DEFAULT 'RECEIVED' CHECK (status IN ('RECEIVED', 'PROCESSED', 'DUPLICATE', 'FAILED')),
                                  received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                                  processed_at TIMESTAMP WITH TIME ZONE NULL
);

CREATE INDEX idx_biller_callbacks_payment_ref ON biller_callbacks (payment_reference);

CREATE TABLE refund_requests (
                                 refund_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                 payment_id UUID NOT NULL REFERENCES payments(payment_id),
                                 requested_by_user_id UUID NOT NULL REFERENCES users(user_id),
                                 reviewed_by_support_id UUID NULL REFERENCES users(user_id),
                                 refund_amount_egp NUMERIC(14, 2) NOT NULL CHECK (refund_amount_egp > 0),
                                 reversed_commission_egp NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (reversed_commission_egp >= 0),
                                 status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
                                 reason TEXT NOT NULL,
                                 review_note TEXT NULL,
                                 created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                                 reviewed_at TIMESTAMP WITH TIME ZONE NULL
);

-- Link deferred FKs on ledger_entries now that payments and refund_requests exist
ALTER TABLE ledger_entries
    ADD CONSTRAINT fk_ledger_payment FOREIGN KEY (payment_id) REFERENCES payments(payment_id),
    ADD CONSTRAINT fk_ledger_refund FOREIGN KEY (refund_id) REFERENCES refund_requests(refund_id);