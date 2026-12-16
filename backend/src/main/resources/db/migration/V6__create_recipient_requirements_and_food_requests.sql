CREATE TABLE feedconnect.recipient_requirements (
    id UUID PRIMARY KEY,
    recipient_user_id UUID NOT NULL REFERENCES feedconnect.users(id) ON DELETE CASCADE,
    animal_category VARCHAR(80) NOT NULL,
    food_requirement VARCHAR(80) NOT NULL,
    capacity NUMERIC(12, 3) NOT NULL,
    capacity_unit VARCHAR(24) NOT NULL,
    available BOOLEAN NOT NULL,
    availability_notes VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_recipient_requirements_id_user UNIQUE (id, recipient_user_id),
    CONSTRAINT uq_recipient_requirements_match UNIQUE (
        recipient_user_id, animal_category, food_requirement, capacity_unit
    ),
    CONSTRAINT ck_recipient_requirements_capacity CHECK (capacity > 0)
);

CREATE TABLE feedconnect.food_requests (
    id UUID PRIMARY KEY,
    listing_id UUID NOT NULL REFERENCES feedconnect.food_listings(id),
    recipient_id UUID NOT NULL REFERENCES feedconnect.users(id),
    requirement_id UUID NOT NULL,
    requested_quantity NUMERIC(12, 3) NOT NULL,
    quantity_unit VARCHAR(24) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'REQUESTED',
    stock_reserved BOOLEAN NOT NULL DEFAULT FALSE,
    accepted_at TIMESTAMPTZ,
    decided_by UUID REFERENCES feedconnect.users(id),
    decision_reason VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_food_requests_recipient_requirement
        FOREIGN KEY (requirement_id, recipient_id)
        REFERENCES feedconnect.recipient_requirements(id, recipient_user_id),
    CONSTRAINT ck_food_requests_quantity CHECK (requested_quantity > 0),
    CONSTRAINT ck_food_requests_status CHECK (
        status IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'CANCELLED')
    ),
    CONSTRAINT ck_food_requests_reservation CHECK (
        (status = 'ACCEPTED') = stock_reserved
    ),
    CONSTRAINT ck_food_requests_accepted_at CHECK (
        status <> 'ACCEPTED' OR accepted_at IS NOT NULL
    )
);

CREATE TABLE feedconnect.recipient_requirement_events (
    id UUID PRIMARY KEY,
    requirement_id UUID NOT NULL REFERENCES feedconnect.recipient_requirements(id) ON DELETE CASCADE,
    actor_user_id UUID NOT NULL REFERENCES feedconnect.users(id),
    action VARCHAR(16) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_recipient_requirement_event_action CHECK (action IN ('CREATED', 'UPDATED', 'REMOVED'))
);

CREATE TABLE feedconnect.food_request_events (
    id UUID PRIMARY KEY,
    request_id UUID NOT NULL REFERENCES feedconnect.food_requests(id) ON DELETE CASCADE,
    actor_user_id UUID NOT NULL REFERENCES feedconnect.users(id),
    action VARCHAR(16) NOT NULL,
    previous_status VARCHAR(16),
    new_status VARCHAR(16) NOT NULL,
    reason VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_food_request_event_status CHECK (
        (previous_status IS NULL OR previous_status IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'CANCELLED'))
        AND new_status IN ('REQUESTED', 'ACCEPTED', 'REJECTED', 'CANCELLED')
    )
);

CREATE INDEX ix_recipient_requirements_match
    ON feedconnect.recipient_requirements (
        recipient_user_id, available, animal_category, food_requirement, capacity_unit
    );
CREATE INDEX ix_food_requests_recipient_created
    ON feedconnect.food_requests (recipient_id, created_at DESC);
CREATE INDEX ix_food_requests_listing_created
    ON feedconnect.food_requests (listing_id, created_at DESC);
CREATE INDEX ix_food_requests_requirement_status
    ON feedconnect.food_requests (requirement_id, status);
CREATE UNIQUE INDEX uq_food_requests_active_pair
    ON feedconnect.food_requests (listing_id, recipient_id)
    WHERE status IN ('REQUESTED', 'ACCEPTED');
CREATE INDEX ix_recipient_requirement_events_time
    ON feedconnect.recipient_requirement_events (requirement_id, occurred_at DESC);
CREATE INDEX ix_food_request_events_time
    ON feedconnect.food_request_events (request_id, occurred_at DESC);
