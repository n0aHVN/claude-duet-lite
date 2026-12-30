-- An event that the user described in the chat comes from no email (CDL-58)
ALTER TABLE calendar_change ALTER COLUMN source_message_id DROP NOT NULL;
-- The card that this one took the place of after a correction in the chat
ALTER TABLE approval ADD COLUMN replaces_id UUID REFERENCES approval (id) ON DELETE SET NULL;
ALTER TABLE approval ADD CONSTRAINT approval_replaces_check CHECK (action = 'CHANGE_CALENDAR' OR replaces_id IS NULL);
