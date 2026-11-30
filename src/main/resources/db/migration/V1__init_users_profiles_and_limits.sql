-- V1: Users, Customer & Agent Profiles, Account Blocks, and System Limit Configs

CREATE TABLE users (
                       user_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                       first_name VARCHAR(100) NOT NULL,
                       last_name VARCHAR(100) NOT NULL,
                       phone_number VARCHAR(20) NOT NULL UNIQUE,
                       email VARCHAR(255) NOT NULL UNIQUE,
                       password_hash VARCHAR(255) NOT NULL,
                       role VARCHAR(30) NOT NULL CHECK (role IN ('CUSTOMER', 'AGENT', 'SUPPORT', 'ADMIN')),
                       account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (account_status IN ('ACTIVE', 'BLOCKED')),
                       created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE customer_profiles (
                                   customer_id UUID PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
                                   verification_level VARCHAR(20) NOT NULL DEFAULT 'BASIC' CHECK (verification_level IN ('BASIC', 'VERIFIED')),
                                   daily_limit_egp NUMERIC(14, 2) NOT NULL DEFAULT 5000.00 CHECK (daily_limit_egp > 0),
                                   limit_exceeded_count INT NOT NULL DEFAULT 0 CHECK (limit_exceeded_count >= 0),
                                   verified_at TIMESTAMP WITH TIME ZONE NULL
);

CREATE TABLE agent_profiles (
                                agent_id UUID PRIMARY KEY REFERENCES users(user_id) ON DELETE CASCADE,
                                terminal_code VARCHAR(50) NOT NULL UNIQUE,
                                is_active BOOLEAN NOT NULL DEFAULT TRUE,
                                registered_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE account_blocks (
                                block_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                user_id UUID NOT NULL REFERENCES users(user_id),
                                blocked_by_user_id UUID NULL REFERENCES users(user_id),
                                unblocked_by_user_id UUID NULL REFERENCES users(user_id),
                                trigger_type VARCHAR(30) NOT NULL CHECK (trigger_type IN ('VELOCITY_RULE', 'MANUAL_SUPPORT')),
                                reason TEXT NOT NULL,
                                status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'UNBLOCKED')),
                                blocked_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
                                expires_at TIMESTAMP WITH TIME ZONE NULL,
                                unblocked_at TIMESTAMP WITH TIME ZONE NULL
);

CREATE TABLE system_limit_configs (
                                      config_id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                      tier VARCHAR(20) NOT NULL UNIQUE CHECK (tier IN ('BASIC', 'VERIFIED')),
                                      min_payment_amount_egp NUMERIC(14, 2) NOT NULL CHECK (min_payment_amount_egp > 0),
                                      max_single_payment_egp NUMERIC(14, 2) NOT NULL CHECK (max_single_payment_egp >= min_payment_amount_egp),
                                      daily_payment_limit_egp NUMERIC(14, 2) NOT NULL CHECK (daily_payment_limit_egp > 0),                                      velocity_max_attempts INT NOT NULL DEFAULT 5 CHECK (velocity_max_attempts > 0),
                                      velocity_window_seconds INT NOT NULL DEFAULT 60 CHECK (velocity_window_seconds > 0),
                                      temp_block_duration_minutes INT NOT NULL DEFAULT 10 CHECK (temp_block_duration_minutes > 0),
                                      agent_commission_rate NUMERIC(6, 4) NOT NULL DEFAULT 0.4000 CHECK (agent_commission_rate >= 0 AND agent_commission_rate <= 1),
                                      daily_limit_timezone VARCHAR(50) NOT NULL DEFAULT 'Africa/Cairo',
                                      updated_by_admin_id UUID NULL REFERENCES users(user_id),
                                      updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);