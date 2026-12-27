-- CDL-17: an action can also wait for the approval of the user.
ALTER TABLE span
    DROP CONSTRAINT span_decision_check,
    ADD CONSTRAINT span_decision_check CHECK (decision IN ('ALLOW', 'ASK', 'DENY'));
