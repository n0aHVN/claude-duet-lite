-- Where in the text of an opened email the words are that an answer is based on. Only the place is saved, not the words.
CREATE TABLE evidence_passage (
    run_id   UUID    NOT NULL,
    position INTEGER NOT NULL,
    -- Counted in the text as the tool returns it
    start    INTEGER NOT NULL CHECK (start >= 0),
    length   INTEGER NOT NULL CHECK (length > 0),
    PRIMARY KEY (run_id, position, start),
    FOREIGN KEY (run_id, position) REFERENCES evidence (run_id, position) ON DELETE CASCADE
);
