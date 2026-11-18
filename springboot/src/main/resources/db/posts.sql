-- 原始 posts 表缺少审核状态。先检查字段，避免重启时报重复字段错误。
SET @posts_status_ddl = IF(
    EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'posts'
          AND column_name = 'status'
    ),
    'SELECT 1',
    'ALTER TABLE `posts` ADD COLUMN `status` varchar(32) NOT NULL DEFAULT ''待审核'' COMMENT ''审核状态'''
);
PREPARE posts_status_statement FROM @posts_status_ddl;
EXECUTE posts_status_statement;
DEALLOCATE PREPARE posts_status_statement;
