CREATE TABLE feedconnect.food_listings (
    id UUID PRIMARY KEY,
    provider_id UUID NOT NULL REFERENCES feedconnect.users(id),
    title VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    ingredients TEXT NOT NULL,
    quantity_total NUMERIC(12, 3) NOT NULL,
    quantity_remaining NUMERIC(12, 3) NOT NULL,
    quantity_unit VARCHAR(24) NOT NULL,
    prepared_at TIMESTAMPTZ NOT NULL,
    storage_conditions VARCHAR(500) NOT NULL,
    pickup_deadline TIMESTAMPTZ NOT NULL,
    pickup_address VARCHAR(300) NOT NULL,
    pickup_city VARCHAR(120) NOT NULL,
    pickup_latitude NUMERIC(9, 6) NOT NULL,
    pickup_longitude NUMERIC(9, 6) NOT NULL,
    ingredients_disclosed BOOLEAN NOT NULL,
    storage_details_disclosed BOOLEAN NOT NULL,
    status VARCHAR(24) NOT NULL,
    eligibility_status VARCHAR(24) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_food_listings_quantity CHECK (
        quantity_total > 0 AND quantity_remaining >= 0 AND quantity_remaining <= quantity_total
    ),
    CONSTRAINT ck_food_listings_time_order CHECK (prepared_at < pickup_deadline),
    CONSTRAINT ck_food_listings_latitude CHECK (pickup_latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_food_listings_longitude CHECK (pickup_longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_food_listings_status CHECK (
        status IN ('DRAFT', 'ACTIVE', 'PARTIALLY_ALLOCATED', 'ALLOCATED', 'EXPIRED', 'WITHDRAWN')
    ),
    CONSTRAINT ck_food_listings_eligibility CHECK (
        eligibility_status IN ('PENDING_REVIEW', 'PROVISIONAL_ELIGIBLE', 'INELIGIBLE')
    )
);

CREATE TABLE feedconnect.food_listing_suitability (
    id UUID PRIMARY KEY,
    listing_id UUID NOT NULL REFERENCES feedconnect.food_listings(id) ON DELETE CASCADE,
    animal_category VARCHAR(80) NOT NULL,
    food_requirement VARCHAR(80) NOT NULL,
    CONSTRAINT uq_food_listing_suitability UNIQUE (listing_id, animal_category, food_requirement)
);

CREATE TABLE feedconnect.food_listing_events (
    id UUID PRIMARY KEY,
    listing_id UUID NOT NULL REFERENCES feedconnect.food_listings(id) ON DELETE CASCADE,
    actor_user_id UUID REFERENCES feedconnect.users(id),
    action VARCHAR(24) NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    reason VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_food_listings_provider_created
    ON feedconnect.food_listings (provider_id, created_at DESC);
CREATE INDEX ix_food_listings_discovery
    ON feedconnect.food_listings (status, eligibility_status, pickup_deadline);
CREATE INDEX ix_food_listings_expiration
    ON feedconnect.food_listings (pickup_deadline)
    WHERE status IN ('ACTIVE', 'PARTIALLY_ALLOCATED');
CREATE INDEX ix_food_suitability_match
    ON feedconnect.food_listing_suitability (animal_category, food_requirement, listing_id);
CREATE INDEX ix_food_listing_events_listing_time
    ON feedconnect.food_listing_events (listing_id, occurred_at DESC);
