ALTER TABLE feedconnect.food_allocations
    DROP CONSTRAINT ck_food_allocations_status;
ALTER TABLE feedconnect.food_allocations
    ADD CONSTRAINT ck_food_allocations_status CHECK (
        status IN ('RESERVED', 'CANCELLED', 'EXPIRED', 'DELIVERED')
    );
ALTER TABLE feedconnect.food_allocation_events
    DROP CONSTRAINT ck_food_allocation_event_status;
ALTER TABLE feedconnect.food_allocation_events
    ADD CONSTRAINT ck_food_allocation_event_status CHECK (
        (previous_status IS NULL OR previous_status IN ('RESERVED', 'CANCELLED', 'EXPIRED', 'DELIVERED'))
        AND new_status IN ('RESERVED', 'CANCELLED', 'EXPIRED', 'DELIVERED')
    );

ALTER TABLE feedconnect.delivery_assignments
    ADD COLUMN delivery_confirmed_by UUID REFERENCES feedconnect.users(id),
    ADD COLUMN quantity_delivered NUMERIC(12, 3),
    ADD COLUMN delivery_notes VARCHAR(500),
    ADD CONSTRAINT ck_delivery_assignments_delivered_quantity CHECK (
        quantity_delivered IS NULL OR quantity_delivered > 0
    );

CREATE TABLE feedconnect.otp_challenges (
    id UUID PRIMARY KEY,
    assignment_id UUID NOT NULL
        REFERENCES feedconnect.delivery_assignments(id) ON DELETE CASCADE,
    purpose VARCHAR(12) NOT NULL,
    code_digest CHAR(64) NOT NULL,
    status VARCHAR(12) NOT NULL,
    attempt_count SMALLINT NOT NULL DEFAULT 0,
    issued_by UUID NOT NULL REFERENCES feedconnect.users(id),
    expires_at TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_otp_challenges_purpose CHECK (purpose IN ('PICKUP', 'DELIVERY')),
    CONSTRAINT ck_otp_challenges_status CHECK (status IN ('ACTIVE', 'CONSUMED', 'EXPIRED', 'LOCKED')),
    CONSTRAINT ck_otp_challenges_attempts CHECK (attempt_count BETWEEN 0 AND 5),
    CONSTRAINT ck_otp_challenges_expiration CHECK (expires_at > created_at),
    CONSTRAINT ck_otp_challenges_consumed CHECK (
        (status = 'CONSUMED' AND consumed_at IS NOT NULL)
        OR (status <> 'CONSUMED' AND consumed_at IS NULL)
    )
);

CREATE UNIQUE INDEX uq_otp_challenges_active_purpose
    ON feedconnect.otp_challenges (assignment_id, purpose)
    WHERE status = 'ACTIVE';
CREATE INDEX ix_otp_challenges_issuance_limit
    ON feedconnect.otp_challenges (assignment_id, purpose, created_at DESC);

CREATE TABLE feedconnect.delivery_utilizations (
    id UUID PRIMARY KEY,
    assignment_id UUID NOT NULL UNIQUE
        REFERENCES feedconnect.delivery_assignments(id) ON DELETE CASCADE,
    recipient_id UUID NOT NULL REFERENCES feedconnect.users(id),
    status VARCHAR(24) NOT NULL,
    quantity_received NUMERIC(12, 3) NOT NULL,
    quantity_utilized NUMERIC(12, 3) NOT NULL,
    notes VARCHAR(500),
    reported_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_delivery_utilizations_status CHECK (
        status IN ('UTILIZED', 'PARTIALLY_UTILIZED', 'UNSUITABLE')
    ),
    CONSTRAINT ck_delivery_utilizations_quantities CHECK (
        quantity_received > 0
        AND quantity_utilized >= 0
        AND quantity_utilized <= quantity_received
    ),
    CONSTRAINT ck_delivery_utilizations_status_quantity CHECK (
        (status = 'UTILIZED' AND quantity_utilized = quantity_received)
        OR (status = 'PARTIALLY_UTILIZED' AND quantity_utilized > 0 AND quantity_utilized < quantity_received)
        OR (status = 'UNSUITABLE' AND quantity_utilized = 0)
    ),
    CONSTRAINT ck_delivery_utilizations_unsuitable_notes CHECK (
        status <> 'UNSUITABLE' OR (notes IS NOT NULL AND length(trim(notes)) > 0)
    )
);

CREATE TABLE feedconnect.audit_events (
    id UUID PRIMARY KEY,
    actor_user_id UUID,
    aggregate_type VARCHAR(32) NOT NULL,
    aggregate_id UUID NOT NULL,
    action VARCHAR(32) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32),
    occurred_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_audit_events_aggregate_time
    ON feedconnect.audit_events (aggregate_type, aggregate_id, occurred_at DESC);
CREATE INDEX ix_audit_events_actor_time
    ON feedconnect.audit_events (actor_user_id, occurred_at DESC);

CREATE FUNCTION feedconnect.capture_audit_event()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
DECLARE
    row_data JSONB := to_jsonb(NEW);
    actor_value TEXT;
    aggregate_value TEXT;
    occurred_value TEXT;
    action_value TEXT;
BEGIN
    actor_value := row_data ->> 'actor_user_id';
    aggregate_value := row_data ->> TG_ARGV[1];
    occurred_value := row_data ->> 'occurred_at';
    action_value := COALESCE(row_data ->> TG_ARGV[2], row_data ->> 'new_status', 'CHANGED');

    INSERT INTO feedconnect.audit_events (
        id, actor_user_id, aggregate_type, aggregate_id, action,
        previous_status, new_status, occurred_at
    ) VALUES (
        gen_random_uuid(),
        NULLIF(actor_value, '')::UUID,
        TG_ARGV[0],
        aggregate_value::UUID,
        action_value,
        row_data ->> TG_ARGV[3],
        row_data ->> TG_ARGV[4],
        COALESCE(NULLIF(occurred_value, '')::TIMESTAMPTZ, now())
    );
    RETURN NEW;
END;
$$;

CREATE FUNCTION feedconnect.reject_audit_event_mutation()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    RAISE EXCEPTION 'audit_events is append-only'
        USING ERRCODE = '55000';
END;
$$;

CREATE TRIGGER audit_events_no_update
    BEFORE UPDATE OR DELETE ON feedconnect.audit_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.reject_audit_event_mutation();

CREATE TRIGGER audit_food_listing_events
    AFTER INSERT ON feedconnect.food_listing_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'FOOD_LISTING', 'listing_id', 'action', 'previous_status', 'new_status'
    );
CREATE TRIGGER audit_food_request_events
    AFTER INSERT ON feedconnect.food_request_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'FOOD_REQUEST', 'request_id', 'action', 'previous_status', 'new_status'
    );
CREATE TRIGGER audit_food_allocation_events
    AFTER INSERT ON feedconnect.food_allocation_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'FOOD_ALLOCATION', 'allocation_id', 'action', 'previous_status', 'new_status'
    );
CREATE TRIGGER audit_delivery_assignment_events
    AFTER INSERT ON feedconnect.delivery_assignment_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'DELIVERY_ASSIGNMENT', 'assignment_id', 'action', 'previous_status', 'new_status'
    );
CREATE TRIGGER audit_profile_verification_events
    AFTER INSERT ON feedconnect.profile_verification_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'USER_PROFILE', 'user_id', 'new_status', 'previous_status', 'new_status'
    );
CREATE TRIGGER audit_account_status_events
    AFTER INSERT ON feedconnect.account_status_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'USER_ACCOUNT', 'user_id', 'new_status', 'previous_status', 'new_status'
    );
CREATE TRIGGER audit_recipient_requirement_events
    AFTER INSERT ON feedconnect.recipient_requirement_events
    FOR EACH ROW EXECUTE FUNCTION feedconnect.capture_audit_event(
        'RECIPIENT_REQUIREMENT', 'requirement_id', 'action', '', ''
    );
