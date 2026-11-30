-- V5: Notification Templates, Notifications, and Daily Settlement Reconciliation

CREATE TABLE notification_templates (
                                        template_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                        channel VARCHAR(20) NOT NULL CHECK (channel IN ('SMS', 'EMAIL', 'PUSH')),
                                        event_type VARCHAR(40) NOT NULL CHECK (event_type IN ('PAYMENT_COMPLETED', 'PAYMENT_FAILED', 'UNREAD_ALERT')),
                                        message_template TEXT NOT NULL,
                                        is_active BOOLEAN NOT NULL DEFAULT TRUE,
                                        CONSTRAINT uq_template_channel_event UNIQUE (channel, event_type)
);

CREATE TABLE notifications (
                               notification_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                               payment_id UUID NOT NULL REFERENCES payments(payment_id),
                               user_id UUID NULL REFERENCES users(user_id),
                               template_id UUID NOT NULL REFERENCES notification_templates(template_id),
                               channel VARCHAR(20) NOT NULL CHECK (channel IN ('SMS', 'EMAIL', 'PUSH')),
                               recipient_contact VARCHAR(255) NULL,
                               message_body TEXT NOT NULL,
                               delivery_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'UNDELIVERED')),
                               attempt_count INT NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
                               in_recovery_queue BOOLEAN NOT NULL DEFAULT FALSE,
                               created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                               last_attempt_at TIMESTAMP WITH TIME ZONE NULL,
                               next_retry_at TIMESTAMP WITH TIME ZONE NULL,
                               sent_at TIMESTAMP WITH TIME ZONE NULL,
                               failure_reason TEXT NULL
);

CREATE INDEX idx_notifications_recovery ON notifications (delivery_status, in_recovery_queue, next_retry_at);

CREATE TABLE settlement_files (
                                  file_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                  biller_id UUID NOT NULL REFERENCES billers(biller_id),
                                  file_name VARCHAR(255) NOT NULL UNIQUE,
                                  settlement_date DATE NOT NULL,
                                  record_count INT NOT NULL CHECK (record_count >= 0),
                                  total_amount_egp NUMERIC(14, 2) NOT NULL CHECK (total_amount_egp >= 0),
                                  is_complete BOOLEAN NOT NULL DEFAULT TRUE,
                                  received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE reconciliation_reports (
                                        report_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                        file_id UUID NOT NULL UNIQUE REFERENCES settlement_files(file_id),
                                        biller_id UUID NOT NULL REFERENCES billers(biller_id),
                                        generated_by_admin_id UUID NULL REFERENCES users(user_id),
                                        settlement_date DATE NOT NULL,
                                        file_record_count INT NOT NULL,
                                        file_total_amount_egp NUMERIC(14, 2) NOT NULL,
                                        paylink_record_count INT NOT NULL,
                                        paylink_total_amount_egp NUMERIC(14, 2) NOT NULL,
                                        matched_count INT NOT NULL DEFAULT 0,
                                        mismatched_count INT NOT NULL DEFAULT 0,
                                        resolved_unknown_count INT NOT NULL DEFAULT 0,
                                        status VARCHAR(30) NOT NULL CHECK (status IN ('BALANCED', 'DISCREPANCY_FOUND')),
                                        generated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE reconciliation_items (
                                      item_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                      report_id UUID NOT NULL REFERENCES reconciliation_reports(report_id) ON DELETE CASCADE,
                                      payment_id UUID NULL REFERENCES payments(payment_id),
                                      external_reference VARCHAR(120) NOT NULL,
                                      discrepancy_type VARCHAR(40) NOT NULL CHECK (discrepancy_type IN (
                                                                                                        'MISSING_IN_BILLER', 'MISSING_IN_PAYLINK', 'AMOUNT_MISMATCH', 'STATUS_MISMATCH'
                                          )),
                                      file_amount_egp NUMERIC(14, 2) NULL,
                                      system_amount_egp NUMERIC(14, 2) NULL,
                                      status VARCHAR(20) NOT NULL CHECK (status IN ('MATCHED', 'MISMATCHED', 'PENDING_REVIEW', 'RESOLVED')),
                                      difference_reason TEXT NULL,
                                      resolved_at TIMESTAMP WITH TIME ZONE NULL
);

CREATE INDEX idx_reconciliation_items_report ON reconciliation_items (report_id, status);