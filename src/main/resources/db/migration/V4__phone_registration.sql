ALTER TABLE sys_user MODIFY username VARCHAR(64) NULL;
ALTER TABLE sys_user MODIFY password_hash VARCHAR(255) NULL;
ALTER TABLE sys_user MODIFY nickname VARCHAR(64) NULL;
ALTER TABLE sys_user ADD COLUMN contact_phone_hash BINARY(32) NULL;
CREATE UNIQUE INDEX uk_sys_user_phone_hash ON sys_user (contact_phone_hash);
