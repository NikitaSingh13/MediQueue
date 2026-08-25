CREATE INDEX idx_triages_active_queue
    ON triages (department, status, priority_score DESC, created_at ASC);
