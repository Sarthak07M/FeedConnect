CREATE INDEX ix_food_listings_admin_status_created
    ON feedconnect.food_listings (status, created_at DESC, id);
CREATE INDEX ix_food_listings_admin_title_prefix
    ON feedconnect.food_listings (lower(title) text_pattern_ops);
CREATE INDEX ix_food_allocations_admin_status_created
    ON feedconnect.food_allocations (status, created_at DESC, id);
CREATE INDEX ix_delivery_assignments_admin_status_updated
    ON feedconnect.delivery_assignments (status, updated_at DESC, id);
CREATE INDEX ix_audit_events_time_id
    ON feedconnect.audit_events (occurred_at DESC, id);
CREATE INDEX ix_audit_events_aggregate_action_time
    ON feedconnect.audit_events (aggregate_type, action, occurred_at DESC, id);
