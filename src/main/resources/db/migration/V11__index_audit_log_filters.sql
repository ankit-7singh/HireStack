CREATE INDEX idx_audit_created_at
    ON audit_logs (created_at);

CREATE INDEX idx_audit_action_created_at
    ON audit_logs (action, created_at);

CREATE INDEX idx_audit_entity_created_at
    ON audit_logs (entity_type, created_at);

CREATE INDEX idx_audit_entity_account_created_at
    ON audit_logs (entity_type, entity_id, created_at);
