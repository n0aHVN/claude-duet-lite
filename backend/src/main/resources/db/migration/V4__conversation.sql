CREATE TABLE conversation (
    id              UUID PRIMARY KEY,
    user_id         UUID        NOT NULL REFERENCES app_user (id),
    created_at      TIMESTAMPTZ NOT NULL,
    last_message_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX conversation_user_last_idx ON conversation (user_id, last_message_at);

-- Empty for runs from before this migration
ALTER TABLE run ADD COLUMN conversation_id UUID REFERENCES conversation (id) ON DELETE CASCADE;

CREATE INDEX run_conversation_started_idx ON run (conversation_id, started_at);

-- The emails and events that a reply names. The text of an email or event is never saved.
CREATE TABLE evidence (
    run_id       UUID        NOT NULL REFERENCES run (id) ON DELETE CASCADE,
    position     INTEGER     NOT NULL CHECK (position > 0),
    source_id    TEXT        NOT NULL,
    source_type  TEXT        NOT NULL CHECK (source_type IN ('GMAIL', 'CALENDAR')),
    provider_id  TEXT        NOT NULL,
    retrieved_at TIMESTAMPTZ NOT NULL,
    sender       TEXT,
    subject      TEXT,
    sent_at      TIMESTAMPTZ,
    title        TEXT,
    starts_at    TIMESTAMPTZ,
    ends_at      TIMESTAMPTZ,
    all_day      BOOLEAN,
    PRIMARY KEY (run_id, position),
    CHECK (source_type = 'GMAIL' OR (sender IS NULL AND subject IS NULL AND sent_at IS NULL)),
    CHECK (source_type = 'CALENDAR'
        OR (title IS NULL AND starts_at IS NULL AND ends_at IS NULL AND all_day IS NULL))
);

ALTER TABLE route_decision
    DROP CONSTRAINT route_decision_recommended_pattern_check,
    DROP CONSTRAINT route_decision_selected_pattern_check,
    ADD CONSTRAINT route_decision_recommended_pattern_check CHECK (recommended_pattern IN
        ('WORKFLOW', 'SINGLE_AGENT', 'MULTI_AGENT', 'DIRECT_TOOL', 'ANSWER_FROM_CONTEXT', 'CLARIFY', 'DENY')),
    ADD CONSTRAINT route_decision_selected_pattern_check CHECK (selected_pattern IN
        ('WORKFLOW', 'SINGLE_AGENT', 'MULTI_AGENT', 'DIRECT_TOOL', 'ANSWER_FROM_CONTEXT', 'CLARIFY', 'DENY'));
