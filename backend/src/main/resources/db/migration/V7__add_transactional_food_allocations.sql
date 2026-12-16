ALTER TABLE feedconnect.food_requests
    DROP CONSTRAINT ck_food_requests_status;
ALTER TABLE feedconnect.food_requests
    ADD CONSTRAINT ck_food_requests_status CHECK (
        status IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'EXPIRED')
    );
ALTER TABLE feedconnect.food_requests
    DROP CONSTRAINT ck_food_requests_reservation;
ALTER TABLE feedconnect.food_requests
    DROP COLUMN stock_reserved;

ALTER TABLE feedconnect.food_request_events
    ALTER COLUMN actor_user_id DROP NOT NULL;
ALTER TABLE feedconnect.food_request_events
    DROP CONSTRAINT ck_food_request_event_status;
ALTER TABLE feedconnect.food_request_events
    ADD CONSTRAINT ck_food_request_event_status CHECK (
        (previous_status IS NULL OR previous_status IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'EXPIRED'))
        AND new_status IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'CANCELLED', 'EXPIRED')
    );

CREATE TABLE feedconnect.food_allocations (
    id UUID PRIMARY KEY,
    request_id UUID NOT NULL UNIQUE REFERENCES feedconnect.food_requests(id),
    listing_id UUID NOT NULL REFERENCES feedconnect.food_listings(id),
    recipient_id UUID NOT NULL REFERENCES feedconnect.users(id),
    requirement_id UUID NOT NULL REFERENCES feedconnect.recipient_requirements(id),
    quantity_reserved NUMERIC(12, 3) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_food_allocations_quantity CHECK (quantity_reserved > 0),
    CONSTRAINT ck_food_allocations_status CHECK (status IN ('RESERVED', 'CANCELLED', 'EXPIRED'))
);

CREATE TABLE feedconnect.food_allocation_events (
    id UUID PRIMARY KEY,
    allocation_id UUID NOT NULL REFERENCES feedconnect.food_allocations(id),
    actor_user_id UUID REFERENCES feedconnect.users(id),
    action VARCHAR(16) NOT NULL,
    previous_status VARCHAR(16),
    new_status VARCHAR(16) NOT NULL,
    reason VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_food_allocation_event_status CHECK (
        (previous_status IS NULL OR previous_status IN ('RESERVED', 'CANCELLED', 'EXPIRED'))
        AND new_status IN ('RESERVED', 'CANCELLED', 'EXPIRED')
    )
);

CREATE INDEX ix_food_allocations_listing_status
    ON feedconnect.food_allocations (listing_id, status);
CREATE INDEX ix_food_listings_allocated_expiration
    ON feedconnect.food_listings (pickup_deadline)
    WHERE status = 'ALLOCATED';
CREATE INDEX ix_food_allocations_requirement_status
    ON feedconnect.food_allocations (requirement_id, status);
CREATE INDEX ix_food_allocations_recipient_created
    ON feedconnect.food_allocations (recipient_id, created_at DESC);
CREATE INDEX ix_food_allocation_events_time
    ON feedconnect.food_allocation_events (allocation_id, occurred_at DESC);
