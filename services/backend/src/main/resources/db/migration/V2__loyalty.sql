CREATE TABLE loyalty_programs (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    location_id UUID REFERENCES business_locations (id),
    name VARCHAR(200) NOT NULL,
    public_slug VARCHAR(80) NOT NULL UNIQUE,
    description TEXT,
    terms TEXT,
    program_type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    reward_name VARCHAR(200) NOT NULL,
    reward_description TEXT,
    stamps_required INTEGER NOT NULL,
    min_purchase_amount_minor BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    max_stamps_per_day INTEGER,
    reward_expires_days INTEGER,
    program_expires_at TIMESTAMP,
    reset_behavior VARCHAR(30) NOT NULL,
    welcome_stamps INTEGER NOT NULL DEFAULT 0,
    design_json TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT ck_stamps_required CHECK (stamps_required > 0),
    CONSTRAINT ck_min_purchase CHECK (min_purchase_amount_minor >= 0),
    CONSTRAINT ck_welcome_stamps CHECK (welcome_stamps >= 0)
);
CREATE INDEX ix_programs_business ON loyalty_programs (business_id);

CREATE TABLE loyalty_cards (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    customer_id UUID NOT NULL REFERENCES customers (id),
    program_id UUID NOT NULL REFERENCES loyalty_programs (id),
    stamp_balance INTEGER NOT NULL,
    lifetime_stamps INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    UNIQUE (customer_id, program_id),
    CONSTRAINT ck_stamp_balance CHECK (stamp_balance >= 0)
);
CREATE INDEX ix_cards_business ON loyalty_cards (business_id);

CREATE TABLE purchases (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    location_id UUID REFERENCES business_locations (id),
    customer_id UUID NOT NULL REFERENCES customers (id),
    program_id UUID NOT NULL REFERENCES loyalty_programs (id),
    employee_user_id UUID NOT NULL REFERENCES users (id),
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(3) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    eligible BOOLEAN NOT NULL,
    rejection_reason VARCHAR(80),
    purchased_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT ck_purchase_amount CHECK (amount_minor >= 0),
    UNIQUE (business_id, idempotency_key)
);
CREATE INDEX ix_purchases_business_time ON purchases (business_id, purchased_at);
CREATE INDEX ix_purchases_customer ON purchases (customer_id);

CREATE TABLE loyalty_transactions (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    card_id UUID NOT NULL REFERENCES loyalty_cards (id),
    purchase_id UUID REFERENCES purchases (id),
    transaction_type VARCHAR(40) NOT NULL,
    stamps_delta INTEGER NOT NULL,
    stamp_balance_after INTEGER NOT NULL,
    amount_minor BIGINT,
    idempotency_key VARCHAR(120) NOT NULL,
    actor_user_id UUID REFERENCES users (id),
    note VARCHAR(400),
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (business_id, idempotency_key)
);
CREATE INDEX ix_loyalty_tx_card ON loyalty_transactions (card_id, created_at);
CREATE INDEX ix_loyalty_tx_business_time ON loyalty_transactions (business_id, created_at);

CREATE TABLE rewards (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    card_id UUID NOT NULL REFERENCES loyalty_cards (id),
    program_id UUID NOT NULL REFERENCES loyalty_programs (id),
    customer_id UUID NOT NULL REFERENCES customers (id),
    status VARCHAR(30) NOT NULL,
    reward_name VARCHAR(200) NOT NULL,
    earning_transaction_id UUID REFERENCES loyalty_transactions (id),
    earned_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);
CREATE INDEX ix_rewards_card_status ON rewards (card_id, status);
CREATE INDEX ix_rewards_business ON rewards (business_id);

CREATE TABLE reward_redemptions (
    id UUID PRIMARY KEY,
    business_id UUID NOT NULL REFERENCES businesses (id),
    reward_id UUID NOT NULL UNIQUE REFERENCES rewards (id),
    location_id UUID REFERENCES business_locations (id),
    redeemed_by_user_id UUID NOT NULL REFERENCES users (id),
    idempotency_key VARCHAR(120) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    UNIQUE (business_id, idempotency_key)
);
