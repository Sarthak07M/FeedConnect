ALTER TABLE feedconnect.users
    ADD CONSTRAINT uq_users_id_role UNIQUE (id, role);

CREATE TABLE feedconnect.user_profiles (
    user_id UUID PRIMARY KEY REFERENCES feedconnect.users(id) ON DELETE CASCADE,
    contact_name VARCHAR(120),
    phone_number VARCHAR(32),
    address_line1 VARCHAR(200),
    address_line2 VARCHAR(200),
    city VARCHAR(120),
    region VARCHAR(120),
    postal_code VARCHAR(24),
    country_code VARCHAR(2),
    latitude NUMERIC(9, 6),
    longitude NUMERIC(9, 6),
    verification_status VARCHAR(20) NOT NULL DEFAULT 'NOT_SUBMITTED',
    verification_notes VARCHAR(500),
    verified_by UUID REFERENCES feedconnect.users(id),
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_user_profiles_country_code CHECK (
        country_code IS NULL OR country_code ~ '^[A-Z]{2}$'
    ),
    CONSTRAINT ck_user_profiles_coordinates_pair CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude IS NOT NULL AND longitude IS NOT NULL)
    ),
    CONSTRAINT ck_user_profiles_latitude CHECK (
        latitude IS NULL OR latitude BETWEEN -90 AND 90
    ),
    CONSTRAINT ck_user_profiles_longitude CHECK (
        longitude IS NULL OR longitude BETWEEN -180 AND 180
    ),
    CONSTRAINT ck_user_profiles_verification_status CHECK (
        verification_status IN ('NOT_SUBMITTED', 'PENDING', 'VERIFIED', 'REJECTED')
    ),
    CONSTRAINT ck_user_profiles_verified_actor CHECK (
        (verification_status = 'VERIFIED' AND verified_by IS NOT NULL AND verified_at IS NOT NULL)
        OR (verification_status <> 'VERIFIED' AND verified_by IS NULL AND verified_at IS NULL)
    )
);

CREATE TABLE feedconnect.provider_profiles (
    user_id UUID PRIMARY KEY,
    role VARCHAR(32) NOT NULL DEFAULT 'FOOD_PROVIDER',
    organization_name VARCHAR(150),
    provider_type VARCHAR(32),
    CONSTRAINT ck_provider_profiles_role CHECK (role = 'FOOD_PROVIDER'),
    CONSTRAINT fk_provider_profiles_user_role FOREIGN KEY (user_id, role)
        REFERENCES feedconnect.users(id, role) ON DELETE CASCADE,
    CONSTRAINT ck_provider_profiles_type CHECK (
        provider_type IS NULL OR provider_type IN ('HOSTEL', 'PG', 'MESS', 'RESTAURANT', 'CANTEEN')
    )
);

CREATE TABLE feedconnect.recipient_profiles (
    user_id UUID PRIMARY KEY,
    role VARCHAR(32) NOT NULL,
    organization_name VARCHAR(150),
    animal_categories VARCHAR(500),
    food_requirements VARCHAR(1000),
    capacity NUMERIC(12, 3),
    capacity_unit VARCHAR(24),
    availability VARCHAR(500),
    CONSTRAINT ck_recipient_profiles_role CHECK (role IN ('ANIMAL_NGO', 'INDIVIDUAL_FEEDER')),
    CONSTRAINT fk_recipient_profiles_user_role FOREIGN KEY (user_id, role)
        REFERENCES feedconnect.users(id, role) ON DELETE CASCADE,
    CONSTRAINT ck_feeder_organization_name CHECK (
        role <> 'INDIVIDUAL_FEEDER' OR organization_name IS NULL
    ),
    CONSTRAINT ck_recipient_profiles_capacity CHECK (capacity IS NULL OR capacity > 0)
);

CREATE TABLE feedconnect.delivery_partner_profiles (
    user_id UUID PRIMARY KEY,
    role VARCHAR(32) NOT NULL DEFAULT 'DELIVERY_PARTNER',
    partner_type VARCHAR(16),
    transport_mode VARCHAR(48),
    availability VARCHAR(500),
    CONSTRAINT ck_delivery_profiles_role CHECK (role = 'DELIVERY_PARTNER'),
    CONSTRAINT fk_delivery_profiles_user_role FOREIGN KEY (user_id, role)
        REFERENCES feedconnect.users(id, role) ON DELETE CASCADE,
    CONSTRAINT ck_delivery_profiles_type CHECK (
        partner_type IS NULL OR partner_type IN ('VOLUNTEER', 'PROFESSIONAL')
    )
);

CREATE TABLE feedconnect.profile_verification_events (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES feedconnect.users(id) ON DELETE CASCADE,
    actor_user_id UUID NOT NULL REFERENCES feedconnect.users(id),
    previous_status VARCHAR(20) NOT NULL,
    new_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_profile_verification_event_previous CHECK (
        previous_status IN ('NOT_SUBMITTED', 'PENDING', 'VERIFIED', 'REJECTED')
    ),
    CONSTRAINT ck_profile_verification_event_new CHECK (
        new_status IN ('NOT_SUBMITTED', 'PENDING', 'VERIFIED', 'REJECTED')
    ),
    CONSTRAINT ck_profile_verification_event_change CHECK (previous_status <> new_status)
);

CREATE TABLE feedconnect.account_status_events (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES feedconnect.users(id) ON DELETE CASCADE,
    actor_user_id UUID NOT NULL REFERENCES feedconnect.users(id),
    previous_status VARCHAR(16) NOT NULL,
    new_status VARCHAR(16) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_account_status_event_previous CHECK (previous_status IN ('ACTIVE', 'DISABLED')),
    CONSTRAINT ck_account_status_event_new CHECK (new_status IN ('ACTIVE', 'DISABLED')),
    CONSTRAINT ck_account_status_event_change CHECK (previous_status <> new_status)
);

CREATE INDEX ix_user_profiles_verification_status_updated
    ON feedconnect.user_profiles (verification_status, updated_at);
CREATE INDEX ix_profile_verification_events_user_time
    ON feedconnect.profile_verification_events (user_id, occurred_at DESC);
CREATE INDEX ix_account_status_events_user_time
    ON feedconnect.account_status_events (user_id, occurred_at DESC);
