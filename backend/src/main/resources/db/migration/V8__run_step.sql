-- The finished steps of a run, so that an interrupted one can continue (CDL-31). MODEL and READ rows are deleted when the
-- run ends. CHANGE rows stay with the run: their key prevents that something is made twice.
CREATE TABLE run_step (
    run_id      UUID        NOT NULL REFERENCES run (id) ON DELETE CASCADE,
    step_key    TEXT        NOT NULL,
    kind        TEXT        NOT NULL CHECK (kind IN ('MODEL', 'READ', 'CHANGE')),
    status      TEXT        NOT NULL CHECK (status IN ('STARTED', 'DONE')),
    -- Only for MODEL: another prompt means that the app was updated
    prompt_hash TEXT        CHECK ((prompt_hash IS NOT NULL) = (kind = 'MODEL')),
    -- MODEL: the answer. READ: the IDs that were found, never the content. CHANGE: the ID of what was made
    result      JSONB,
    created_at  TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (run_id, step_key)
);
