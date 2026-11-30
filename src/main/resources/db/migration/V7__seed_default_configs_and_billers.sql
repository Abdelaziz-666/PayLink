-- V7: Reference Seed Data (Platform Wallet, System Limits, Billers, Services, Fee Tiers, Notification Templates)

-- 1. Platform Revenue Wallet
INSERT INTO wallets (wallet_id, user_id, wallet_type, currency, total_balance_egp, held_balance_egp, status)
VALUES ('00000000-0000-0000-0000-000000000001', NULL, 'PLATFORM_REVENUE', 'EGP', 0.00, 0.00, 'ACTIVE');

-- 2. System Tier Limit Configs (BASIC vs VERIFIED per US #18, US #19, US #24)
INSERT INTO system_limit_configs (
    tier, min_payment_amount_egp, max_single_payment_egp, daily_payment_limit_egp,
    velocity_max_attempts, velocity_window_seconds, temp_block_duration_minutes,
    agent_commission_rate, daily_limit_timezone
) VALUES
      ('BASIC', 5.00, 10000.00, 5000.00, 5, 60, 10, 0.4000, 'Africa/Cairo'),
      ('VERIFIED', 5.00, 10000.00, 30000.00, 5, 60, 10, 0.4000, 'Africa/Cairo');

-- 3. Biller Providers (ElectroCo, AquaCo, TopUpNet, NetCo per Section 2 & US #14, #15, NFR-02)
INSERT INTO billers (biller_id, biller_code, name, category, protocol, response_mode, supports_async_callback, timeout_seconds, callback_deadline_minutes, is_active)
VALUES
    ('11111111-1111-1111-1111-111111111101', 'ELECTROCO', 'ElectroCo Egypt', 'ELECTRICITY', 'REST_JSON', 'IMMEDIATE', FALSE, 10, 30, TRUE),
    ('11111111-1111-1111-1111-111111111102', 'AQUACO', 'AquaCo Water Utilities', 'WATER', 'SOAP_XML', 'IMMEDIATE', FALSE, 10, 30, TRUE),
    ('11111111-1111-1111-1111-111111111103', 'TOPUPNET', 'TopUpNet Telecom', 'MOBILE_TOPUP', 'REST_JSON', 'ASYNCHRONOUS', TRUE, 10, 30, TRUE),
    ('11111111-1111-1111-1111-111111111104', 'NETCO', 'NetCo Fiber & ADSL', 'INTERNET', 'BATCH_CSV', 'BATCH', FALSE, 10, 60, TRUE);

-- 4. Biller Services (Fee models per US #24 Scenario 1)
INSERT INTO services (service_id, biller_id, service_code, name, fee_model_type, supports_inquiry, min_amount_egp, max_amount_egp, base_fee_value, min_fee_egp, is_active)
VALUES
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111101', 'ELEC_POSTPAID', 'Electricity Postpaid Bill', 'FIXED', TRUE, 5.00, 10000.00, 2.5000, 2.50, TRUE),
    ('22222222-2222-2222-2222-222222222202', '11111111-1111-1111-1111-111111111102', 'WATER_MONTHLY', 'Monthly Water Bill', 'FIXED', TRUE, 5.00, 10000.00, 2.5000, 2.50, TRUE),
    ('22222222-2222-2222-2222-222222222203', '11111111-1111-1111-1111-111111111103', 'MOBILE_RECHARGE', 'Instant Mobile Top-Up', 'PERCENTAGE_MIN', FALSE, 5.00, 1000.00, 0.0150, 1.00, TRUE),
    ('22222222-2222-2222-2222-222222222204', '11111111-1111-1111-1111-111111111104', 'HOME_INTERNET', 'Home Internet Subscription', 'TIERED', TRUE, 50.00, 5000.00, 0.0000, 2.00, TRUE);

-- 5. Tiered Fees for Home Internet (2 EGP up to 200 EGP, 4 EGP above 200 EGP)
INSERT INTO fee_tiers (service_id, up_to_amount_egp, fee_amount_egp)
VALUES
    ('22222222-2222-2222-2222-222222222204', 200.00, 2.00),
    ('22222222-2222-2222-2222-222222222204', 5000.00, 4.00);

-- 6. Service Input Fields
INSERT INTO service_input_fields (service_id, field_key, label, data_type, validation_regex, is_required)
VALUES
    ('22222222-2222-2222-2222-222222222201', 'meter_number', 'Electricity Meter Number', 'NUMERIC', '^[0-9]{8,14}$', TRUE),
    ('22222222-2222-2222-2222-222222222202', 'subscription_id', 'Water Subscription ID', 'NUMERIC', '^[0-9]{6,12}$', TRUE),
    ('22222222-2222-2222-2222-222222222203', 'mobile_number', 'Egyptian Mobile Number', 'PHONE', '^01[0125][0-9]{8}$', TRUE),
    ('22222222-2222-2222-2222-222222222204', 'landline_number', 'Landline Number with Area Code', 'PHONE', '^0[2-9][0-9]{7,8}$', TRUE);

-- 7. Notification Templates (SMS, PUSH, EMAIL per US #22 & US #23)
INSERT INTO notification_templates (channel, event_type, message_template, is_active)
VALUES
    ('SMS', 'PAYMENT_COMPLETED', 'PayLink: Your payment of {{amount}} EGP for {{service}} (Ref: {{reference}}) succeeded.', TRUE),
    ('SMS', 'PAYMENT_FAILED', 'PayLink: Your payment of {{amount}} EGP for {{service}} (Ref: {{reference}}) failed. Any held funds were released.', TRUE),
    ('PUSH', 'PAYMENT_COMPLETED', 'Payment Succeeded: {{amount}} EGP paid for {{service}} (Ref: {{reference}}).', TRUE),
    ('PUSH', 'PAYMENT_FAILED', 'Payment Failed: {{amount}} EGP for {{service}} (Ref: {{reference}}). Held funds released.', TRUE),
    ('EMAIL', 'PAYMENT_COMPLETED', 'Your PayLink payment {{reference}} of {{amount}} EGP has been completed.', TRUE),
    ('EMAIL', 'PAYMENT_FAILED', 'Your PayLink payment {{reference}} of {{amount}} EGP has failed. Any held funds were released.', TRUE);