-- 校园认证统一改为四项资料人工审核；四项资料均为明文。
-- 旧资料无法可靠推导学号、姓名、学校、校区，旧记录保留 ID 但需用户重新提交。
ALTER TABLE campus_identity_verification ADD COLUMN student_number VARCHAR(512) NOT NULL DEFAULT '';
ALTER TABLE campus_identity_verification ADD COLUMN real_name VARCHAR(1024) NOT NULL DEFAULT '';
ALTER TABLE campus_identity_verification ADD COLUMN school_name VARCHAR(128) NOT NULL DEFAULT '';
ALTER TABLE campus_identity_verification ADD COLUMN campus_name VARCHAR(128) NOT NULL DEFAULT '';

UPDATE campus_identity_verification
SET status = 'REJECTED',
    review_reason = '认证流程已调整，请填写学号、姓名、学校和校区后重新提交',
    reviewed_by = NULL,
    reviewed_at = NULL,
    updated_at = CURRENT_TIMESTAMP,
    version = version + 1;

ALTER TABLE campus_identity_verification DROP COLUMN school_email_ciphertext;
ALTER TABLE campus_identity_verification DROP COLUMN school_email_hash;
ALTER TABLE campus_identity_verification DROP COLUMN school_email_masked;
ALTER TABLE campus_identity_verification DROP COLUMN method;
ALTER TABLE campus_identity_verification DROP COLUMN material_url;
ALTER TABLE campus_identity_verification DROP COLUMN evidence_description_ciphertext;

ALTER TABLE campus_identity_verification ALTER COLUMN student_number DROP DEFAULT;
ALTER TABLE campus_identity_verification ALTER COLUMN real_name DROP DEFAULT;
ALTER TABLE campus_identity_verification ALTER COLUMN school_name DROP DEFAULT;
ALTER TABLE campus_identity_verification ALTER COLUMN campus_name DROP DEFAULT;
ALTER TABLE campus_identity_verification MODIFY COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;
