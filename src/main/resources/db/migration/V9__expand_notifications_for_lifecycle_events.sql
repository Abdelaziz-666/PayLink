-- V9: Allow non-payment lifecycle notifications (refunds, account upgrades, blocks/unblocks)

ALTER TABLE notifications
    ALTER COLUMN payment_id DROP NOT NULL;

ALTER TABLE notification_templates
    DROP CONSTRAINT IF EXISTS notification_templates_event_type_check;

ALTER TABLE notification_templates
    ADD CONSTRAINT notification_templates_event_type_check CHECK (event_type IN (
        'PAYMENT_COMPLETED', 'PAYMENT_FAILED',
        'REFUND_APPROVED', 'REFUND_REJECTED',
        'ACCOUNT_UPGRADED', 'ACCOUNT_BLOCKED', 'ACCOUNT_UNBLOCKED',
        'UNREAD_ALERT'
    ));

INSERT INTO notification_templates (channel, event_type, message_template, is_active)
VALUES
    ('SMS', 'REFUND_APPROVED', 'PayLink: Your refund of {{amount}} EGP for {{reference}} was APPROVED and credited to your wallet.', TRUE),
    ('PUSH', 'REFUND_APPROVED', 'Refund Approved: {{amount}} EGP credited to your wallet (Ref: {{reference}}).', TRUE),
    ('EMAIL', 'REFUND_APPROVED', 'Your PayLink refund for {{reference}} ({{amount}} EGP) has been approved. Note: {{reason}}', TRUE),

    ('SMS', 'REFUND_REJECTED', 'PayLink: Your refund request for {{reference}} ({{amount}} EGP) was REJECTED. Reason: {{reason}}', TRUE),
    ('PUSH', 'REFUND_REJECTED', 'Refund Rejected: Request for {{reference}} ({{amount}} EGP) was declined. {{reason}}', TRUE),
    ('EMAIL', 'REFUND_REJECTED', 'Your PayLink refund request for {{reference}} ({{amount}} EGP) has been rejected. Reason: {{reason}}', TRUE),

    ('SMS', 'ACCOUNT_UPGRADED', 'PayLink: Congratulations! Your account has been upgraded to {{tier}} (Daily limit: {{limit}} EGP).', TRUE),
    ('PUSH', 'ACCOUNT_UPGRADED', 'Account Upgraded: You are now {{tier}} with a {{limit}} EGP daily limit.', TRUE),
    ('EMAIL', 'ACCOUNT_UPGRADED', 'Your PayLink account has been upgraded to {{tier}}. New daily limit: {{limit}} EGP. Reason: {{reason}}', TRUE),

    ('SMS', 'ACCOUNT_BLOCKED', 'PayLink Alert: Your account has been blocked ({{trigger}}). Reason: {{reason}}', TRUE),
    ('PUSH', 'ACCOUNT_BLOCKED', 'Account Blocked ({{trigger}}): {{reason}}', TRUE),
    ('EMAIL', 'ACCOUNT_BLOCKED', 'Security alert: Your PayLink account was blocked ({{trigger}}). Reason: {{reason}}', TRUE),

    ('SMS', 'ACCOUNT_UNBLOCKED', 'PayLink: Your account has been unblocked by Support and is now ACTIVE.', TRUE),
    ('PUSH', 'ACCOUNT_UNBLOCKED', 'Account Unblocked: Your PayLink account is active again.', TRUE),
    ('EMAIL', 'ACCOUNT_UNBLOCKED', 'Your PayLink account has been unblocked by Support and is now ACTIVE.', TRUE)
ON CONFLICT (channel, event_type) DO NOTHING;