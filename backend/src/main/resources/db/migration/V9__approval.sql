-- An action that waits for the user, and what became of it (ADR 0013, ADR 0014). It stays when Google is disconnected.
CREATE TABLE approval (
    id          UUID PRIMARY KEY,
    run_id      UUID        NOT NULL UNIQUE REFERENCES run (id) ON DELETE CASCADE,
    user_id     UUID        NOT NULL REFERENCES app_user (id),
    action      TEXT        NOT NULL CHECK (action IN ('SEND_REPLY', 'SEND_NEW_EMAIL')),
    -- SHA-256 of the exact content
    fingerprint TEXT        NOT NULL CHECK (fingerprint ~ '^[0-9a-f]{64}$'),
    state       TEXT        NOT NULL CHECK (state IN ('WAITING', 'SENDING', 'SENT', 'FAILED', 'UNKNOWN', 'DENIED',
                                                      'EXPIRED', 'REPLACED', 'CANCELLED')),
    created_at  TIMESTAMPTZ NOT NULL,
    expires_at  TIMESTAMPTZ NOT NULL CHECK (expires_at > created_at),
    decided_at  TIMESTAMPTZ,
    CHECK ((decided_at IS NULL) = (state = 'WAITING'))
);

-- The email that the user sees on the card. Deleted when Google is disconnected.
CREATE TABLE outgoing_email (
    approval_id         UUID PRIMARY KEY REFERENCES approval (id) ON DELETE CASCADE,
    -- Both filled for a reply, both empty for a new email
    reply_to_message_id TEXT,
    thread_id           TEXT,
    recipient           TEXT  NOT NULL CHECK (length(recipient) BETWEEN 3 AND 254),
    recipient_name      TEXT CHECK (length(recipient_name) <= 200),
    subject             TEXT  NOT NULL CHECK (length(subject) BETWEEN 1 AND 500 AND subject !~ '[\r\n]'),
    -- Encrypted with the key of the Google token
    encrypted_text      BYTEA NOT NULL,
    gmail_message_id    TEXT,
    sent_at             TIMESTAMPTZ,
    CHECK ((reply_to_message_id IS NULL) = (thread_id IS NULL)),
    CHECK (thread_id IS NOT NULL OR (recipient_name IS NULL AND length(subject) <= 200)),
    CHECK ((gmail_message_id IS NULL) = (sent_at IS NULL))
);
