-- V1: core schema for FoodBridge.
-- Rules that must hold in the database, not only in Java, are written here as constraints.

-- ---------------------------------------------------------------------------
-- users: donors and receivers (admin is outside the first increment)
-- ---------------------------------------------------------------------------
CREATE TABLE users (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name         VARCHAR(120)  NOT NULL,
    email             VARCHAR(255)  NOT NULL,
    password_hash     VARCHAR(255)  NOT NULL,          -- never a raw password
    phone             VARCHAR(30),
    address           VARCHAR(255),
    organization_name VARCHAR(150),                    -- supermarket, bakery, charity...
    role              VARCHAR(20)   NOT NULL,
    active            BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email      UNIQUE (email),
    CONSTRAINT ck_users_email_lc   CHECK (email = lower(email)),
    CONSTRAINT ck_users_role       CHECK (role IN ('DONOR', 'RECEIVER'))
);

-- ---------------------------------------------------------------------------
-- food_categories
-- ---------------------------------------------------------------------------
CREATE TABLE food_categories (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        VARCHAR(80)  NOT NULL,
    description VARCHAR(255),
    CONSTRAINT uq_food_categories_name UNIQUE (name)
);

-- ---------------------------------------------------------------------------
-- food_donations: one listing. A request is for the whole listing.
-- EXPIRED is not stored: expiry is decided at read time (available_until > now()).
-- ---------------------------------------------------------------------------
CREATE TABLE food_donations (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    donor_id         BIGINT        NOT NULL REFERENCES users (id),
    category_id      BIGINT        NOT NULL REFERENCES food_categories (id),
    title            VARCHAR(150)  NOT NULL,
    description      TEXT,
    quantity         NUMERIC(10,2) NOT NULL,
    unit             VARCHAR(30)   NOT NULL,           -- portions, kg, boxes, trays
    pickup_address   VARCHAR(255)  NOT NULL,
    available_until  TIMESTAMPTZ   NOT NULL,           -- collection deadline
    expiry_or_use_by TIMESTAMPTZ,
    allergen_info    TEXT,                             -- "unknown" must be stated, not left empty
    status           VARCHAR(20)   NOT NULL DEFAULT 'AVAILABLE',
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_donations_quantity CHECK (quantity > 0),
    CONSTRAINT ck_donations_status   CHECK (status IN ('AVAILABLE', 'RESERVED', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX ix_donations_browse ON food_donations (status, available_until);
CREATE INDEX ix_donations_donor  ON food_donations (donor_id);

-- ---------------------------------------------------------------------------
-- donation_requests: a receiver asks for a donation
-- ---------------------------------------------------------------------------
CREATE TABLE donation_requests (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    donation_id BIGINT      NOT NULL REFERENCES food_donations (id),
    receiver_id BIGINT      NOT NULL REFERENCES users (id),
    message     TEXT,
    status      VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    requested_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_requests_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'COMPLETED'))
);

CREATE INDEX ix_requests_donation ON donation_requests (donation_id);
CREATE INDEX ix_requests_receiver ON donation_requests (receiver_id);

-- THE INVARIANT'S BACKSTOP:
-- at most one APPROVED (or later COMPLETED) request per donation.
-- Application code is the first guard; this index is the last one.
CREATE UNIQUE INDEX one_approval_per_donation
    ON donation_requests (donation_id)
    WHERE status IN ('APPROVED', 'COMPLETED');

-- A receiver cannot hold two live requests for the same donation.
CREATE UNIQUE INDEX one_live_request_per_receiver
    ON donation_requests (donation_id, receiver_id)
    WHERE status IN ('PENDING', 'APPROVED', 'COMPLETED');
