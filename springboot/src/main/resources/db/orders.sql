-- 补齐原始数据库脚本缺失的订单表，重复启动时保留已有订单。
CREATE TABLE IF NOT EXISTS `orders` (
    `id` int NOT NULL AUTO_INCREMENT COMMENT 'ID',
    `goods_name` varchar(255) DEFAULT NULL COMMENT '商品名称快照',
    `goods_img` varchar(255) DEFAULT NULL COMMENT '商品图片快照',
    `order_no` varchar(64) DEFAULT NULL COMMENT '订单编号',
    `total` decimal(10, 2) DEFAULT NULL COMMENT '订单总价',
    `time` varchar(32) DEFAULT NULL COMMENT '下单时间',
    `pay_no` varchar(64) DEFAULT NULL COMMENT '支付单号',
    `pay_time` varchar(32) DEFAULT NULL COMMENT '支付时间',
    `user_id` int DEFAULT NULL COMMENT '买家ID',
    `address` varchar(255) DEFAULT NULL COMMENT '收货地址快照',
    `phone` varchar(255) DEFAULT NULL COMMENT '联系电话快照',
    `user_name` varchar(255) DEFAULT NULL COMMENT '收货人姓名快照',
    `status` varchar(32) DEFAULT NULL COMMENT '订单状态',
    `sale_id` int DEFAULT NULL COMMENT '卖家ID',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_orders_order_no` (`order_no`),
    KEY `idx_orders_user_id` (`user_id`),
    KEY `idx_orders_sale_id` (`sale_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='订单信息';
