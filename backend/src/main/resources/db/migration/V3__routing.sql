ALTER TABLE run
    ADD COLUMN previous_run_id UUID REFERENCES run (id) ON DELETE SET NULL,
    ADD COLUMN reply           TEXT,
    -- Never filled: one run uses several prompts, so each MODEL_CALL span holds its own
    DROP COLUMN prompt_version,
    DROP COLUMN model_id;

CREATE INDEX run_previous_idx ON run (previous_run_id);

CREATE TABLE route_decision (
    run_id              UUID PRIMARY KEY REFERENCES run (id) ON DELETE CASCADE,
    recommended_pattern TEXT CHECK (recommended_pattern IN
        ('WORKFLOW', 'SINGLE_AGENT', 'MULTI_AGENT', 'DIRECT_TOOL', 'CLARIFY', 'DENY')),
    selected_pattern    TEXT NOT NULL CHECK (selected_pattern IN
        ('WORKFLOW', 'SINGLE_AGENT', 'MULTI_AGENT', 'DIRECT_TOOL', 'CLARIFY', 'DENY')),
    workflow            TEXT,
    confidence          DOUBLE PRECISION CHECK (confidence BETWEEN 0 AND 1),
    reason              TEXT NOT NULL,
    CHECK ((selected_pattern = 'WORKFLOW') = (workflow IS NOT NULL))
);
