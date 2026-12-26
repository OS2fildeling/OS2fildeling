-- Add P-nummer column to folder_cvr_access for production unit restriction
ALTER TABLE folder_cvr_access ADD COLUMN p_nummer VARCHAR(10) NULL;
