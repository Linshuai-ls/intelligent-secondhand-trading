-- 新功能独立建表，不覆盖已有商品、订单和聊天记录。
CREATE TABLE IF NOT EXISTS goods_profile (
 goods_id INT NOT NULL PRIMARY KEY, version INT NOT NULL DEFAULT 1,
 facts LONGTEXT NOT NULL, updated_at VARCHAR(32) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS goods_fact_history (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, goods_id INT NOT NULL,
 version INT NOT NULL, seller_id INT NOT NULL, facts LONGTEXT NOT NULL,
 created_at VARCHAR(32) NOT NULL, KEY idx_fact_goods(goods_id,version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS guide_session (
 id VARCHAR(36) NOT NULL PRIMARY KEY, buyer_id INT NOT NULL, title VARCHAR(120) NOT NULL,
 demand LONGTEXT NOT NULL, version INT NOT NULL DEFAULT 0, archived INT NOT NULL DEFAULT 0, created_at VARCHAR(32) NOT NULL,
 updated_at VARCHAR(32) NOT NULL, KEY idx_guide_buyer(buyer_id,updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS guide_demand_history (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, session_id VARCHAR(36) NOT NULL,
 version INT NOT NULL, demand LONGTEXT NOT NULL, created_at VARCHAR(32) NOT NULL,
 UNIQUE KEY uk_demand_version(session_id,version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS guide_message (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, session_id VARCHAR(36) NOT NULL,
 role VARCHAR(16) NOT NULL, content TEXT NOT NULL, created_at VARCHAR(32) NOT NULL,
 KEY idx_guide_message(session_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS guide_recommendation (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, session_id VARCHAR(36) NOT NULL,
 demand_version INT NOT NULL, fingerprint VARCHAR(64) NOT NULL, result LONGTEXT NOT NULL,
 created_at VARCHAR(32) NOT NULL, KEY idx_guide_result(session_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS supplement_inquiry (
 id VARCHAR(36) NOT NULL PRIMARY KEY, session_id VARCHAR(36) NOT NULL,
 goods_id INT NOT NULL, buyer_id INT NOT NULL, seller_id INT NOT NULL,
 field_name VARCHAR(40) NOT NULL, question VARCHAR(1000) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'OPEN', answer VARCHAR(500),
 demand_version INT NOT NULL, product_version INT NOT NULL, created_at VARCHAR(32) NOT NULL,
 answered_at VARCHAR(32), KEY idx_inquiry_seller(seller_id,status), KEY idx_inquiry_buyer(buyer_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
-- 以商品为唯一键，避免多人同时下单购买同一件二手商品。
CREATE TABLE IF NOT EXISTS trade_reservation (
 goods_id INT NOT NULL PRIMARY KEY, order_no VARCHAR(64) NOT NULL,
 order_id INT, created_at VARCHAR(32) NOT NULL, UNIQUE KEY uk_reservation_order(order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS trade_refund (
 order_no VARCHAR(64) NOT NULL PRIMARY KEY, request_no VARCHAR(64) NOT NULL,
 status VARCHAR(20) NOT NULL, updated_at VARCHAR(32) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS trade_payment_attempt (
 order_no VARCHAR(64) NOT NULL PRIMARY KEY, created_at VARCHAR(32) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS local_payment_intent (
 id VARCHAR(36) NOT NULL PRIMARY KEY, order_id INT NOT NULL, buyer_id INT NOT NULL,
 amount DECIMAL(10,2) NOT NULL, status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
 created_at VARCHAR(32) NOT NULL, finished_at VARCHAR(32), KEY idx_local_intent(order_id,created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS local_payment (
 order_id INT NOT NULL PRIMARY KEY, trade_no VARCHAR(64) NOT NULL,
 buyer_id INT NOT NULL, amount DECIMAL(10,2) NOT NULL, status VARCHAR(20) NOT NULL,
 channel VARCHAR(20) NOT NULL DEFAULT 'LOCAL', paid_at VARCHAR(32) NOT NULL,
 payment_method VARCHAR(16) DEFAULT NULL,
 refund_no VARCHAR(64), refund_at VARCHAR(32), UNIQUE KEY uk_local_trade_no(trade_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS local_refund_request (
 id VARCHAR(36) NOT NULL PRIMARY KEY, order_id INT NOT NULL UNIQUE,
 buyer_id INT NOT NULL, seller_id INT NOT NULL, reason VARCHAR(500) NOT NULL,
 status VARCHAR(20) NOT NULL, previous_status VARCHAR(32) NOT NULL,
 requested_at VARCHAR(32) NOT NULL, processed_at VARCHAR(32), decision VARCHAR(500)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS local_refund_event (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, order_id INT NOT NULL,
 action VARCHAR(20) NOT NULL, actor_id INT NOT NULL, note VARCHAR(500) NOT NULL,
 created_at VARCHAR(32) NOT NULL, KEY idx_refund_events(order_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS guide_model_budget (budget_key VARCHAR(160) PRIMARY KEY, used INT NOT NULL DEFAULT 0) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
