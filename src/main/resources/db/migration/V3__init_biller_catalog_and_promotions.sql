-- V3: Biller Catalog, Services, Fee Tiers, Service Input Fields, Bill Inquiries, and Promotions

CREATE TABLE billers (
                         biller_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                         biller_code VARCHAR(50) NOT NULL UNIQUE,
                         name VARCHAR(150) NOT NULL,
                         category VARCHAR(40) NOT NULL CHECK (category IN ('ELECTRICITY', 'WATER', 'MOBILE_TOPUP', 'INTERNET')),
                         protocol VARCHAR(30) NOT NULL CHECK (protocol IN ('REST_JSON', 'SOAP_XML', 'BATCH_CSV')),
                         response_mode VARCHAR(30) NOT NULL CHECK (response_mode IN ('IMMEDIATE', 'ASYNCHRONOUS', 'BATCH')),
                         supports_async_callback BOOLEAN NOT NULL DEFAULT FALSE,
                         timeout_seconds INT NOT NULL DEFAULT 10 CHECK (timeout_seconds > 0),
                         callback_deadline_minutes INT NOT NULL DEFAULT 30 CHECK (callback_deadline_minutes > 0),
                         is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE services (
                          service_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                          biller_id UUID NOT NULL REFERENCES billers(biller_id),
                          service_code VARCHAR(60) NOT NULL UNIQUE,
                          name VARCHAR(150) NOT NULL,
                          fee_model_type VARCHAR(30) NOT NULL CHECK (fee_model_type IN ('FIXED', 'PERCENTAGE_MIN', 'TIERED')),
                          supports_inquiry BOOLEAN NOT NULL DEFAULT TRUE,
                          min_amount_egp NUMERIC(14, 2) NOT NULL CHECK (min_amount_egp > 0),
                          max_amount_egp NUMERIC(14, 2) NOT NULL CHECK (max_amount_egp >= min_amount_egp),
                          base_fee_value NUMERIC(14, 4) NOT NULL DEFAULT 0.0000 CHECK (base_fee_value >= 0),
                          min_fee_egp NUMERIC(14, 2) NOT NULL DEFAULT 0.00 CHECK (min_fee_egp >= 0),
                          is_active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE fee_tiers (
                           tier_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                           service_id UUID NOT NULL REFERENCES services(service_id) ON DELETE CASCADE,
                           up_to_amount_egp NUMERIC(14, 2) NOT NULL CHECK (up_to_amount_egp > 0),
                           fee_amount_egp NUMERIC(14, 2) NOT NULL CHECK (fee_amount_egp >= 0),
                           CONSTRAINT uq_service_fee_tier UNIQUE (service_id, up_to_amount_egp)
);

CREATE TABLE service_input_fields (
                                      field_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                      service_id UUID NOT NULL REFERENCES services(service_id) ON DELETE CASCADE,
                                      field_key VARCHAR(60) NOT NULL,
                                      label VARCHAR(120) NOT NULL,
                                      data_type VARCHAR(20) NOT NULL CHECK (data_type IN ('STRING', 'NUMERIC', 'PHONE')),
                                      validation_regex VARCHAR(255) NULL,
                                      is_required BOOLEAN NOT NULL DEFAULT TRUE,
                                      CONSTRAINT uq_service_field_key UNIQUE (service_id, field_key)
);

CREATE TABLE bill_inquiries (
                                inquiry_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                service_id UUID NOT NULL REFERENCES services(service_id),
                                initiated_by_user_id UUID NOT NULL REFERENCES users(user_id),
                                biller_account_ref VARCHAR(100) NOT NULL,
                                input_payload JSONB NOT NULL DEFAULT '{}'::jsonb,
                                biller_inquiry_ref VARCHAR(120) NULL,
                                due_amount_egp NUMERIC(14, 2) NULL CHECK (due_amount_egp IS NULL OR due_amount_egp >= 0),
                                status VARCHAR(20) NOT NULL CHECK (status IN ('SUCCESS', 'FAILED')),
                                created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE promotions (
                            promotion_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                            biller_id UUID NOT NULL REFERENCES billers(biller_id),
                            service_id UUID NULL REFERENCES services(service_id),
                            created_by_admin_id UUID NOT NULL REFERENCES users(user_id),
                            name VARCHAR(150) NOT NULL,
                            discount_percentage NUMERIC(5, 2) NOT NULL CHECK (discount_percentage > 0 AND discount_percentage <= 100),
                            start_at TIMESTAMP WITH TIME ZONE NOT NULL,
                            end_at TIMESTAMP WITH TIME ZONE NOT NULL,
                            is_active BOOLEAN NOT NULL DEFAULT TRUE,
                            CONSTRAINT chk_promotion_dates CHECK (end_at > start_at)
);