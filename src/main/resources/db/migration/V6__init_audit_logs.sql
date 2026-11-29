-- V6: Immutable Audit Trail

CREATE TABLE audit_logs (
                            audit_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                            actor_user_id UUID NULL REFERENCES users(user_id),
                            ledger_entry_id UUID NULL UNIQUE REFERENCES ledger_entries(entry_id),
                            actor_type VARCHAR(20) NOT NULL CHECK (actor_type IN ('USER', 'SYSTEM')),
                            action_type VARCHAR(80) NOT NULL,
                            entity_type VARCHAR(80) NOT NULL,
                            entity_id UUID NOT NULL,
                            amount_egp NUMERIC(14, 2) NULL,
                            old_value JSONB NULL,
                            new_value JSONB NULL,
                            reason TEXT NULL,
                            created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_entity ON audit_logs (entity_type, entity_id, created_at DESC);
CREATE INDEX idx_audit_logs_actor ON audit_logs (actor_user_id, created_at DESC);