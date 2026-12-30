-- Events that wait for the user on one card (ADR 0006). The brief adds its card below its own reply.
ALTER TABLE approval DROP CONSTRAINT approval_action_check;
ALTER TABLE approval ADD CONSTRAINT approval_action_check
    CHECK (action IN ('SEND_REPLY', 'SEND_NEW_EMAIL', 'CHANGE_CALENDAR'));
ALTER TABLE approval ADD COLUMN from_brief BOOLEAN NOT NULL DEFAULT FALSE;
-- The brief of this run could not read a source, so it stays PARTIAL after every decision
ALTER TABLE approval ADD COLUMN source_missing BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE approval ADD CONSTRAINT approval_from_brief_check CHECK (action = 'CHANGE_CALENDAR' OR NOT from_brief);
ALTER TABLE approval ADD CONSTRAINT approval_source_missing_check CHECK (from_brief OR NOT source_missing);

-- One event of a card. Deleted when Google is disconnected.
CREATE TABLE calendar_change (
    approval_id       UUID    NOT NULL REFERENCES approval (id) ON DELETE CASCADE,
    position          INTEGER NOT NULL CHECK (position BETWEEN 1 AND 5),
    source_message_id TEXT    NOT NULL,
    -- JSON with title, times, place and description, encrypted with the key of the Google token
    encrypted_values  BYTEA   NOT NULL,
    -- SHA-256 of the exact values
    fingerprint       TEXT    NOT NULL CHECK (fingerprint ~ '^[0-9a-f]{64}$'),
    ticked            BOOLEAN NOT NULL DEFAULT TRUE,
    state             TEXT    NOT NULL CHECK (state IN ('PROPOSED', 'STARTED', 'DONE', 'NOT_DONE', 'UNKNOWN')),
    reason            TEXT CHECK (reason IN ('ALREADY_THERE', 'REFUSED', 'NO_PERMISSION', 'CALENDAR_UNREADABLE', 'TOO_LATE')),
    PRIMARY KEY (approval_id, position),
    CHECK ((reason IS NOT NULL) = (state = 'NOT_DONE')),
    CHECK (ticked OR state = 'PROPOSED')
);

CREATE INDEX calendar_change_source ON calendar_change (source_message_id);
