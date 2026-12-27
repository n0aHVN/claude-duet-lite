-- Emails that the app has read (ADR 0011). Preview and text are encrypted with the key of the Google token.
CREATE TABLE email (
    id                UUID PRIMARY KEY,
    user_id           UUID        NOT NULL REFERENCES app_user (id),
    gmail_message_id  TEXT        NOT NULL,
    gmail_thread_id   TEXT        NOT NULL,
    sender            TEXT CHECK (length(sender) <= 500),
    subject           TEXT CHECK (length(subject) <= 500),
    received_at       TIMESTAMPTZ NOT NULL,
    encrypted_preview BYTEA       NOT NULL,
    -- Empty until the email is opened
    encrypted_text    BYTEA,
    text_cut          BOOLEAN     NOT NULL,
    priority          TEXT CHECK (priority IN ('HIGH', 'NORMAL', 'LOW')),
    priority_reason   TEXT CHECK (length(priority_reason) <= 200),
    uncertain         BOOLEAN,
    suspicious        BOOLEAN,
    -- The words in the text that the reason is based on
    quote_start       INTEGER CHECK (quote_start >= 0),
    quote_length      INTEGER CHECK (quote_length > 0),
    rubric_version    TEXT CHECK (length(rubric_version) = 12),
    first_read_at     TIMESTAMPTZ NOT NULL,
    -- Not used yet (CDL-54)
    expires_at        TIMESTAMPTZ,
    -- A Gmail ID is unique only within one mailbox
    UNIQUE (user_id, gmail_message_id),
    CHECK (num_nulls(priority, priority_reason, uncertain, suspicious, rubric_version) IN (0, 5)),
    CHECK ((quote_start IS NULL) = (quote_length IS NULL)),
    CHECK (quote_start IS NULL OR priority IS NOT NULL)
);
