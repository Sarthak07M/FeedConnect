CREATE TABLE feedconnect.delivery_partner_availability (
    partner_id UUID PRIMARY KEY,
    role VARCHAR(32) NOT NULL DEFAULT 'DELIVERY_PARTNER',
    available BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_delivery_availability_role CHECK (role = 'DELIVERY_PARTNER'),
    CONSTRAINT fk_delivery_availability_user_role FOREIGN KEY (partner_id, role)
        REFERENCES feedconnect.users(id, role) ON DELETE CASCADE
);

INSERT INTO feedconnect.delivery_partner_availability (partner_id, available, updated_at)
SELECT id, FALSE, now()
FROM feedconnect.users
WHERE role = 'DELIVERY_PARTNER';

CREATE TABLE feedconnect.delivery_assignments (
    id UUID PRIMARY KEY,
    allocation_id UUID NOT NULL UNIQUE
        REFERENCES feedconnect.food_allocations(id) ON DELETE CASCADE,
    partner_id UUID REFERENCES feedconnect.users(id),
    status VARCHAR(16) NOT NULL,
    assigned_at TIMESTAMPTZ,
    picked_up_at TIMESTAMPTZ,
    delivered_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_delivery_assignments_status CHECK (
        status IN ('OPEN', 'ASSIGNED', 'REJECTED', 'PICKED_UP', 'DELIVERED', 'FAILED', 'CANCELLED')
    ),
    CONSTRAINT ck_delivery_assignments_partner CHECK (
        (status = 'OPEN' AND partner_id IS NULL)
        OR status = 'CANCELLED'
        OR (status NOT IN ('OPEN', 'CANCELLED') AND partner_id IS NOT NULL)
    ),
    CONSTRAINT ck_delivery_assignments_timestamps CHECK (
        (picked_up_at IS NULL OR assigned_at IS NOT NULL)
        AND (delivered_at IS NULL OR picked_up_at IS NOT NULL)
    )
);

CREATE TABLE feedconnect.delivery_assignment_events (
    id UUID PRIMARY KEY,
    assignment_id UUID NOT NULL
        REFERENCES feedconnect.delivery_assignments(id) ON DELETE CASCADE,
    actor_user_id UUID REFERENCES feedconnect.users(id),
    action VARCHAR(16) NOT NULL,
    previous_status VARCHAR(16),
    new_status VARCHAR(16) NOT NULL,
    reason VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_delivery_assignment_event_action CHECK (
        action IN ('CREATED', 'ACCEPTED', 'REJECTED', 'REASSIGNED', 'PICKED_UP', 'DELIVERED', 'FAILED', 'CANCELLED')
    ),
    CONSTRAINT ck_delivery_assignment_event_status CHECK (
        (previous_status IS NULL OR previous_status IN (
            'OPEN', 'ASSIGNED', 'REJECTED', 'PICKED_UP', 'DELIVERED', 'FAILED', 'CANCELLED'
        ))
        AND new_status IN ('OPEN', 'ASSIGNED', 'REJECTED', 'PICKED_UP', 'DELIVERED', 'FAILED', 'CANCELLED')
    )
);

CREATE INDEX ix_delivery_assignments_status_created
    ON feedconnect.delivery_assignments (status, created_at, id);
CREATE INDEX ix_delivery_assignments_partner_status
    ON feedconnect.delivery_assignments (partner_id, status, updated_at DESC);
CREATE INDEX ix_delivery_assignment_events_assignment_time
    ON feedconnect.delivery_assignment_events (assignment_id, occurred_at DESC);

INSERT INTO feedconnect.delivery_assignments (
    id, allocation_id, status, created_at, updated_at
)
SELECT gen_random_uuid(), allocation.id, 'OPEN', allocation.created_at, allocation.updated_at
FROM feedconnect.food_allocations allocation
WHERE allocation.status = 'RESERVED';

INSERT INTO feedconnect.delivery_assignment_events (
    id, assignment_id, actor_user_id, action, previous_status, new_status, reason, occurred_at
)
SELECT gen_random_uuid(), assignment.id, listing.provider_id, 'CREATED', NULL, 'OPEN',
       'Created for an existing reserved allocation.', assignment.created_at
FROM feedconnect.delivery_assignments assignment
JOIN feedconnect.food_allocations allocation ON allocation.id = assignment.allocation_id
JOIN feedconnect.food_listings listing ON listing.id = allocation.listing_id;
