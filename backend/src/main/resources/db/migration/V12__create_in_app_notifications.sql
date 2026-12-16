CREATE TABLE feedconnect.notifications (
    id UUID PRIMARY KEY,
    recipient_user_id UUID NOT NULL
        REFERENCES feedconnect.users(id) ON DELETE CASCADE,
    notification_type VARCHAR(40) NOT NULL,
    title VARCHAR(120) NOT NULL,
    message VARCHAR(500) NOT NULL,
    resource_type VARCHAR(32),
    resource_id UUID,
    created_at TIMESTAMPTZ NOT NULL,
    read_at TIMESTAMPTZ,
    CONSTRAINT ck_notifications_type CHECK (
        notification_type IN (
            'FOOD_REQUEST_CREATED',
            'FOOD_REQUEST_ACCEPTED',
            'FOOD_REQUEST_REJECTED',
            'FOOD_REQUEST_CANCELLED',
            'DELIVERY_ASSIGNMENT_AVAILABLE',
            'DELIVERY_ASSIGNMENT_ACCEPTED',
            'DELIVERY_ASSIGNMENT_REJECTED',
            'DELIVERY_PICKED_UP',
            'DELIVERY_COMPLETED',
            'DELIVERY_FAILED',
            'DELIVERY_CANCELLED',
            'DELIVERY_REASSIGNED',
            'UTILIZATION_REPORTED',
            'PROFILE_VERIFICATION_UPDATED',
            'ACCOUNT_STATUS_UPDATED'
        )
    ),
    CONSTRAINT ck_notifications_resource CHECK (
        (resource_type IS NULL AND resource_id IS NULL)
        OR (resource_type IS NOT NULL AND resource_id IS NOT NULL)
    )
);

CREATE INDEX ix_notifications_recipient_created
    ON feedconnect.notifications (recipient_user_id, created_at DESC, id);
CREATE INDEX ix_notifications_unread_recipient_created
    ON feedconnect.notifications (recipient_user_id, created_at DESC, id)
    WHERE read_at IS NULL;
