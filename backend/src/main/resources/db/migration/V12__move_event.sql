-- A line of a card can also move an event that is already in the calendar (CDL-57, ADR 0015)
ALTER TABLE calendar_change ADD COLUMN kind TEXT NOT NULL DEFAULT 'CREATE' CHECK (kind IN ('CREATE', 'MOVE'));
ALTER TABLE calendar_change ADD COLUMN event_id TEXT;
-- What Google calls the state of the event on the card. A changed event has another one, and is not moved.
ALTER TABLE calendar_change ADD COLUMN event_version TEXT;
ALTER TABLE calendar_change ADD CONSTRAINT calendar_change_move_check
    CHECK ((kind = 'MOVE') = (event_id IS NOT NULL) AND (kind = 'MOVE') = (event_version IS NOT NULL));

ALTER TABLE calendar_change DROP CONSTRAINT calendar_change_reason_check;
ALTER TABLE calendar_change ADD CONSTRAINT calendar_change_reason_check
    CHECK (reason IN ('ALREADY_THERE', 'REFUSED', 'NO_PERMISSION', 'CALENDAR_UNREADABLE', 'TOO_LATE', 'EVENT_CHANGED'));
