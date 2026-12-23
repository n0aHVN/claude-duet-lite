CREATE TABLE app_user (
    id             UUID PRIMARY KEY,
    google_subject TEXT        NOT NULL UNIQUE,
    email          TEXT        NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL
);

CREATE TABLE oauth_credential (
    user_id                 UUID PRIMARY KEY REFERENCES app_user (id),
    -- Always true and unique, so only one Google connection can exist
    singleton               BOOLEAN     NOT NULL DEFAULT TRUE UNIQUE CHECK (singleton),
    encrypted_refresh_token BYTEA       NOT NULL,
    granted_scopes          TEXT        NOT NULL,
    status                  TEXT        NOT NULL CHECK (status IN ('ACTIVE', 'REAUTH_REQUIRED')),
    connected_at            TIMESTAMPTZ NOT NULL,
    updated_at              TIMESTAMPTZ NOT NULL
);

CREATE TABLE run (
    id             UUID PRIMARY KEY,
    user_id        UUID        NOT NULL REFERENCES app_user (id),
    request        TEXT        NOT NULL,
    status         TEXT CHECK (status IN ('COMPLETED', 'PARTIAL', 'WAITING_APPROVAL', 'FAILED', 'LIMIT_REACHED')),
    stop_reason    TEXT,
    prompt_version TEXT,
    model_id       TEXT,
    tokens         INTEGER,
    cost           NUMERIC(12, 6),
    started_at     TIMESTAMPTZ NOT NULL,
    finished_at    TIMESTAMPTZ
);

CREATE INDEX run_user_started_idx ON run (user_id, started_at);

CREATE TABLE span (
    id             UUID PRIMARY KEY,
    run_id         UUID        NOT NULL REFERENCES run (id) ON DELETE CASCADE,
    type           TEXT        NOT NULL,
    name           TEXT        NOT NULL,
    sanitized_args JSONB,
    decision       TEXT CHECK (decision IN ('ALLOW', 'DENY')),
    outcome        TEXT        NOT NULL,
    error_code     TEXT,
    duration_ms    BIGINT      NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL
);

CREATE INDEX span_run_idx ON span (run_id, created_at);

-- Copied from org/springframework/session/jdbc/schema-postgresql.sql (Spring Session 4.2.0)
CREATE TABLE SPRING_SESSION (
    PRIMARY_ID CHAR(36) NOT NULL,
    SESSION_ID CHAR(36) NOT NULL,
    CREATION_TIME BIGINT NOT NULL,
    LAST_ACCESS_TIME BIGINT NOT NULL,
    MAX_INACTIVE_INTERVAL INT NOT NULL,
    EXPIRY_TIME BIGINT NOT NULL,
    PRINCIPAL_NAME VARCHAR(100),
    CONSTRAINT SPRING_SESSION_PK PRIMARY KEY (PRIMARY_ID)
);

CREATE UNIQUE INDEX SPRING_SESSION_IX1 ON SPRING_SESSION (SESSION_ID);
CREATE INDEX SPRING_SESSION_IX2 ON SPRING_SESSION (EXPIRY_TIME);
CREATE INDEX SPRING_SESSION_IX3 ON SPRING_SESSION (PRINCIPAL_NAME);

CREATE TABLE SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID CHAR(36) NOT NULL,
    ATTRIBUTE_NAME VARCHAR(200) NOT NULL,
    ATTRIBUTE_BYTES BYTEA NOT NULL,
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_PK PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    CONSTRAINT SPRING_SESSION_ATTRIBUTES_FK FOREIGN KEY (SESSION_PRIMARY_ID) REFERENCES SPRING_SESSION(PRIMARY_ID) ON DELETE CASCADE
);
