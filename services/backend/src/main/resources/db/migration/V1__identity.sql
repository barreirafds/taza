CREATE TABLE users (
    id UUID PRIMARY KEY,
    email VARCHAR(320) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(200) NOT NULL,
    phone VARCHAR(40),
    platform_role VARCHAR(40),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES users (id),
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    family_id UUID NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    revoked_at TIMESTAMP,
    replaced_by_hash VARCHAR(128),
    created_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_refresh_tokens_family ON refresh_tokens (family_id);

CREATE TABLE businesses (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    slug VARCHAR(80) NOT NULL UNIQUE,
    legal_name VARCHAR(200),
    timezone VARCHAR(80) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    country VARCHAR(2) NOT NULL,
    logo_url TEXT,
    brand_color VARCHAR(7),
    support_email VARCHAR(320),
    billing_email VARCHAR(320),
    tax_id VARCHAR(40),
    status VARCHAR(30) NOT NULL,
    stripe_customer_id VARCHAR(80),
    limits_resolution_required BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE business_locations (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    name VARCHAR(200) NOT NULL,
    address_line VARCHAR(300),
    city VARCHAR(120),
    postal_code VARCHAR(30),
    country VARCHAR(2),
    timezone VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_locations_business ON business_locations (business_id);

CREATE TABLE business_memberships (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    user_id UUID NOT NULL REFERENCES users (id),
    role VARCHAR(40) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    UNIQUE (business_id, user_id)
);
CREATE INDEX ix_memberships_user ON business_memberships (user_id);

CREATE TABLE employee_permissions (
    id UUID PRIMARY KEY,
    membership_id UUID NOT NULL REFERENCES business_memberships (id),
    permission_key VARCHAR(80) NOT NULL,
    allowed BOOLEAN NOT NULL,
    UNIQUE (membership_id, permission_key)
);

CREATE TABLE customers (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    first_name VARCHAR(120),
    last_name VARCHAR(120),
    email VARCHAR(320),
    phone VARCHAR(40),
    public_code VARCHAR(80) NOT NULL UNIQUE,
    anonymized BOOLEAN NOT NULL DEFAULT FALSE,
    enrolled_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_customers_business ON customers (business_id);
CREATE INDEX ix_customers_business_email ON customers (business_id, email);

CREATE TABLE marketing_consents (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    customer_id UUID NOT NULL REFERENCES customers (id),
    purpose VARCHAR(40) NOT NULL,
    granted BOOLEAN NOT NULL,
    consent_version VARCHAR(40) NOT NULL,
    source VARCHAR(40) NOT NULL,
    recorded_at TIMESTAMP NOT NULL,
    UNIQUE (customer_id, purpose)
);
CREATE INDEX ix_consents_business ON marketing_consents (business_id);
