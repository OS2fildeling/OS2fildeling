-- Opt-in: delete the folder when the cleanup job deletes its last file
ALTER TABLE folder ADD COLUMN auto_delete BOOLEAN NOT NULL DEFAULT FALSE;
