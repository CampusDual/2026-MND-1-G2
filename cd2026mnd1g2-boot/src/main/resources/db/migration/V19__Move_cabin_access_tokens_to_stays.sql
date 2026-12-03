ALTER TABLE cabin_stays ADD COLUMN access_token VARCHAR(64);
ALTER TABLE cabin_stays ADD CONSTRAINT uq_cabin_stays_access_token UNIQUE (access_token);

ALTER TABLE cabins DROP CONSTRAINT uq_cabins_access_token;
ALTER TABLE cabins DROP COLUMN access_token;
