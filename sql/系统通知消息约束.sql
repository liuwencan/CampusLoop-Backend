-- 仅适用于已添加 notice_type 和 extra、仍保留 V13 原检查约束的环境。
-- 若现有约束已允许 NOTICE，无需执行。此脚本不新增字段或表。
ALTER TABLE chat_message
    DROP CHECK ck_chat_message_type,
    DROP CHECK ck_chat_message_payload,
    ADD CONSTRAINT ck_message_kind CHECK (message_type IN ('TEXT','IMAGE','ITEM','NOTICE')),
    ADD CONSTRAINT ck_message_content CHECK (
        (message_type IN ('TEXT','IMAGE') AND content IS NOT NULL AND CHAR_LENGTH(TRIM(content)) > 0
            AND item_id IS NULL AND notice_type IS NULL AND extra IS NULL)
        OR (message_type = 'ITEM' AND item_id IS NOT NULL AND notice_type IS NULL AND extra IS NULL)
        OR (message_type = 'NOTICE' AND item_id IS NULL AND notice_type IS NOT NULL AND extra IS NOT NULL
            AND content IS NOT NULL AND CHAR_LENGTH(TRIM(content)) > 0)
    );
