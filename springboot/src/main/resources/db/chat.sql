-- 一对一聊天中，每个用户各保存一条面向对方的会话。
CREATE TABLE IF NOT EXISTS `chat_group` (
    `id` int NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `chat_user_id` int NOT NULL COMMENT '聊天对象ID',
    `user_id` int NOT NULL COMMENT '会话所属用户ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_chat_group_user_peer` (`user_id`, `chat_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天会话';

CREATE TABLE IF NOT EXISTS `chat_info` (
    `id` int NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `chat_user_id` int NOT NULL COMMENT '接收用户ID',
    `user_id` int NOT NULL COMMENT '发送用户ID',
    `text` text NOT NULL COMMENT '消息内容',
    `isread` varchar(8) NOT NULL DEFAULT '否' COMMENT '接收方是否已读',
    `time` varchar(32) DEFAULT NULL COMMENT '发送时间',
    PRIMARY KEY (`id`),
    KEY `idx_chat_info_receiver_sender_read` (`chat_user_id`, `user_id`, `isread`),
    KEY `idx_chat_info_sender_receiver` (`user_id`, `chat_user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='聊天消息';
