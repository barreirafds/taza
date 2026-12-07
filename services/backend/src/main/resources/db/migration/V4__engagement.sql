CREATE TABLE stored_assets (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    original_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(80) NOT NULL,
    byte_size BIGINT NOT NULL,
    width INTEGER,
    height INTEGER,
    storage_path VARCHAR(400) NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_assets_business ON stored_assets (business_id);

CREATE TABLE wallet_passes (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    card_id UUID NOT NULL REFERENCES loyalty_cards (id),
    provider VARCHAR(20) NOT NULL,
    serial_number VARCHAR(120) NOT NULL UNIQUE,
    authentication_token VARCHAR(120) NOT NULL,
    external_object_id VARCHAR(200),
    sync_status VARCHAR(30) NOT NULL,
    last_synced_at TIMESTAMP,
    last_error VARCHAR(400),
    updated_tag VARCHAR(40) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    UNIQUE (card_id, provider)
);
CREATE INDEX ix_wallet_passes_business ON wallet_passes (business_id);

CREATE TABLE wallet_device_registrations (
    id UUID PRIMARY KEY,
    wallet_pass_id UUID NOT NULL REFERENCES wallet_passes (id),
    device_library_identifier VARCHAR(200) NOT NULL,
    push_token VARCHAR(400),
    created_at TIMESTAMP NOT NULL,
    UNIQUE (wallet_pass_id, device_library_identifier)
);

CREATE TABLE wallet_sync_logs (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    wallet_pass_id UUID REFERENCES wallet_passes (id),
    provider VARCHAR(20) NOT NULL,
    outcome VARCHAR(30) NOT NULL,
    message VARCHAR(400),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_wallet_logs_business ON wallet_sync_logs (business_id, created_at);

CREATE TABLE campaigns (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    program_id UUID REFERENCES loyalty_programs (id),
    campaign_type VARCHAR(40) NOT NULL,
    name VARCHAR(200) NOT NULL,
    status VARCHAR(30) NOT NULL,
    starts_at TIMESTAMP,
    ends_at TIMESTAMP,
    audience VARCHAR(40) NOT NULL,
    usage_limit INTEGER,
    times_applied INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_campaigns_business ON campaigns (business_id, status);

CREATE TABLE campaign_rules (
    id UUID PRIMARY KEY,
    campaign_id UUID NOT NULL REFERENCES campaigns (id),
    rule_key VARCHAR(80) NOT NULL,
    rule_value TEXT NOT NULL,
    UNIQUE (campaign_id, rule_key)
);

CREATE TABLE referrals (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    program_id UUID REFERENCES loyalty_programs (id),
    referrer_customer_id UUID REFERENCES customers (id),
    referred_customer_id UUID REFERENCES customers (id),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_referrals_business ON referrals (business_id);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    business_id UUID REFERENCES businesses (id),
    user_id UUID REFERENCES users (id),
    customer_id UUID REFERENCES customers (id),
    title VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_notifications_user ON notifications (user_id, created_at);

CREATE TABLE audit_logs (
    id UUID PRIMARY KEY,
    business_id UUID REFERENCES businesses (id),
    actor_user_id UUID REFERENCES users (id),
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(80),
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_audit_business ON audit_logs (business_id, created_at);
CREATE INDEX ix_audit_created ON audit_logs (created_at);

CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    business_id UUID REFERENCES businesses (id),
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP NOT NULL,
    last_error VARCHAR(400),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_outbox_pending ON outbox_events (status, next_attempt_at);

CREATE TABLE support_cases (
    id UUID PRIMARY KEY,
    business_id UUID REFERENCES businesses (id),
    opened_by_user_id UUID REFERENCES users (id),
    subject VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_support_status ON support_cases (status, created_at);
