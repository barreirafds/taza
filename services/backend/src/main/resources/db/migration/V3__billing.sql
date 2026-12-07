CREATE TABLE feature_catalog (
    feature_key VARCHAR(80) PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    implementation_status VARCHAR(30) NOT NULL
);

CREATE TABLE subscription_plans (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(80) NOT NULL,
    description TEXT NOT NULL,
    monthly_price_minor BIGINT NOT NULL,
    yearly_price_minor BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    trial_days INTEGER NOT NULL,
    active BOOLEAN NOT NULL,
    sort_order INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE plan_features (
    plan_id UUID NOT NULL REFERENCES subscription_plans (id),
    feature_key VARCHAR(80) NOT NULL REFERENCES feature_catalog (feature_key),
    enabled BOOLEAN NOT NULL,
    PRIMARY KEY (plan_id, feature_key)
);

CREATE TABLE plan_limits (
    plan_id UUID NOT NULL REFERENCES subscription_plans (id),
    limit_key VARCHAR(80) NOT NULL,
    limit_value INTEGER NOT NULL,
    PRIMARY KEY (plan_id, limit_key)
);

CREATE TABLE subscriptions (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL UNIQUE REFERENCES businesses (id),
    plan_id UUID NOT NULL REFERENCES subscription_plans (id),
    status VARCHAR(40) NOT NULL,
    provider_status VARCHAR(40),
    billing_interval VARCHAR(20),
    stripe_customer_id VARCHAR(80),
    stripe_subscription_id VARCHAR(80),
    stripe_price_id VARCHAR(80),
    stripe_schedule_id VARCHAR(80),
    trial_started_at TIMESTAMP,
    trial_end TIMESTAMP,
    activated_at TIMESTAMP,
    current_period_start TIMESTAMP,
    current_period_end TIMESTAMP,
    cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE,
    canceled_at TIMESTAMP,
    renewal_payment_outstanding BOOLEAN NOT NULL DEFAULT FALSE,
    pending_plan_id UUID REFERENCES subscription_plans (id),
    pending_interval VARCHAR(20),
    provider_updated_at TIMESTAMP,
    manual_override_plan_id UUID REFERENCES subscription_plans (id),
    manual_override_until TIMESTAMP,
    manual_override_reason VARCHAR(400),
    manual_override_actor UUID REFERENCES users (id),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_subscriptions_stripe ON subscriptions (stripe_subscription_id);

CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    stripe_invoice_id VARCHAR(80) NOT NULL UNIQUE,
    status VARCHAR(40) NOT NULL,
    amount_due_minor BIGINT NOT NULL,
    amount_paid_minor BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    hosted_invoice_url TEXT,
    invoice_pdf TEXT,
    period_start TIMESTAMP,
    period_end TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_invoices_business ON invoices (business_id, created_at);

CREATE TABLE billing_checkout_sessions (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    plan_id UUID NOT NULL REFERENCES subscription_plans (id),
    billing_interval VARCHAR(20) NOT NULL,
    stripe_session_id VARCHAR(120),
    provider VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    completed_at TIMESTAMP
);

CREATE TABLE billing_events (
    id UUID PRIMARY KEY,
    stripe_event_id VARCHAR(120) NOT NULL UNIQUE,
    event_type VARCHAR(120) NOT NULL,
    provider_created_at TIMESTAMP,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    error_message TEXT,
    processed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_billing_events_status ON billing_events (status, created_at);
