-- V15 保留原始定义以兼容已执行的 Flyway 校验；本迁移移除举报证据、处理动作和处理人。
-- 先按元数据删除依赖约束，兼容 MySQL 自动生成的外键和 CHECK 名称。
SET @report_drop_checks = (
    SELECT GROUP_CONCAT(CONCAT('DROP CHECK `', REPLACE(tc.CONSTRAINT_NAME, '`', '``'), '`') SEPARATOR ', ')
    FROM information_schema.TABLE_CONSTRAINTS tc
    JOIN information_schema.CHECK_CONSTRAINTS cc
      ON cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA AND cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME
    WHERE tc.TABLE_SCHEMA = DATABASE() AND tc.TABLE_NAME = 'user_report'
      AND tc.CONSTRAINT_TYPE = 'CHECK' AND cc.CHECK_CLAUSE LIKE '%handle_action%'
);
SET @report_ddl = IF(@report_drop_checks IS NULL, 'SELECT 1', CONCAT('ALTER TABLE user_report ', @report_drop_checks));
PREPARE report_stmt FROM @report_ddl;
EXECUTE report_stmt;
DEALLOCATE PREPARE report_stmt;

SET @report_drop_fks = (
    SELECT GROUP_CONCAT(CONCAT('DROP FOREIGN KEY `', REPLACE(CONSTRAINT_NAME, '`', '``'), '`') SEPARATOR ', ')
    FROM information_schema.KEY_COLUMN_USAGE
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_report'
      AND COLUMN_NAME = 'handled_by' AND REFERENCED_TABLE_NAME IS NOT NULL
);
SET @report_ddl = IF(@report_drop_fks IS NULL, 'SELECT 1', CONCAT('ALTER TABLE user_report ', @report_drop_fks));
PREPARE report_stmt FROM @report_ddl;
EXECUTE report_stmt;
DEALLOCATE PREPARE report_stmt;

SET @report_drop_columns = (
    SELECT GROUP_CONCAT(CONCAT('DROP COLUMN `', COLUMN_NAME, '`') SEPARATOR ', ')
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user_report'
      AND COLUMN_NAME IN ('evidence', 'handle_action', 'handled_by')
);
SET @report_ddl = IF(@report_drop_columns IS NULL, 'SELECT 1', CONCAT('ALTER TABLE user_report ', @report_drop_columns));
PREPARE report_stmt FROM @report_ddl;
EXECUTE report_stmt;
DEALLOCATE PREPARE report_stmt;
