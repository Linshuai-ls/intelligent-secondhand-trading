CREATE TABLE IF NOT EXISTS app_role (
 id INT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(50) NOT NULL UNIQUE,
 name VARCHAR(60) NOT NULL, permissions TEXT NOT NULL, builtin INT NOT NULL DEFAULT 0
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS app_account_role (
 account_type VARCHAR(10) NOT NULL, account_id INT NOT NULL, role_id INT NOT NULL,
 PRIMARY KEY(account_type,account_id,role_id), KEY idx_account_role(role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS app_account_status (
 account_type VARCHAR(10) NOT NULL, account_id INT NOT NULL,
 enabled INT NOT NULL DEFAULT 1, PRIMARY KEY(account_type,account_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE IF NOT EXISTS app_upload (
 filename VARCHAR(160) NOT NULL PRIMARY KEY, account_type VARCHAR(10) NOT NULL,
 account_id INT NOT NULL, created_at VARCHAR(32) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
