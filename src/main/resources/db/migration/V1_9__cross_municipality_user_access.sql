-- Employees can now be given access to folders in other municipalities; remember which municipality the employee belongs to
ALTER TABLE folder_user_access ADD COLUMN user_cvr VARCHAR(8) NULL;

-- Until now employees could only be shared with inside the folder's own municipality
UPDATE folder_user_access fua JOIN folder f ON f.id = fua.folder_id SET fua.user_cvr = f.municipality_cvr;

-- Needed to email employees when they get or lose access to a folder.
-- IF NOT EXISTS: the one-time link branch (#5) adds the same column.
ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(255) NULL;
