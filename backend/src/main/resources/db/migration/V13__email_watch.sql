-- The email watch (CDL-47): runs that the app starts itself, and the list of emails that it found

-- A run of the timer has no request but a key, which prevents that the same work is done twice.
-- It becomes an app message when it gets a conversation.
ALTER TABLE run ALTER COLUMN request DROP NOT NULL;
ALTER TABLE run ADD COLUMN schedule_key TEXT;
ALTER TABLE run ADD COLUMN read_at TIMESTAMPTZ;
ALTER TABLE run ADD CONSTRAINT run_request_or_key_check CHECK ((request IS NULL) = (schedule_key IS NOT NULL));
ALTER TABLE run ADD CONSTRAINT run_read_at_check CHECK (read_at IS NULL OR schedule_key IS NOT NULL);
ALTER TABLE run ADD CONSTRAINT run_schedule_key_unique UNIQUE (user_id, schedule_key);

CREATE TABLE email_watch (
    user_id         UUID PRIMARY KEY REFERENCES app_user (id),
    -- The very first check. No older email counts.
    started_at      TIMESTAMPTZ NOT NULL,
    checked_until   TIMESTAMPTZ NOT NULL,
    -- The failure that the user was told about last
    last_error_code TEXT
);

-- Only references: sender, subject, text and priority are in the table email (ADR 0011)
CREATE TABLE email_triage (
    id               UUID PRIMARY KEY,
    user_id          UUID        NOT NULL REFERENCES app_user (id),
    gmail_message_id TEXT        NOT NULL,
    received_at      TIMESTAMPTZ,
    found_at         TIMESTAMPTZ NOT NULL,
    -- Found by a catch-up, so it is reported only when it is urgent
    urgent_only      BOOLEAN     NOT NULL,
    status           TEXT        NOT NULL CHECK (status IN ('NEW', 'WAITING', 'FAILED', 'DONE')),
    attempts         INTEGER     NOT NULL DEFAULT 0 CHECK (attempts BETWEEN 0 AND 3),
    reported_run_id  UUID        REFERENCES run (id) ON DELETE SET NULL,
    done_at          TIMESTAMPTZ,
    UNIQUE (user_id, gmail_message_id),
    CHECK ((status = 'DONE') = (done_at IS NOT NULL))
);
