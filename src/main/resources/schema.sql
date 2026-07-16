CREATE TABLE IF NOT EXISTS sql_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    connection_id VARCHAR(64) NOT NULL,
    sql TEXT NOT NULL,
    executed_at DATETIME NOT NULL,
    affected_rows INT DEFAULT 0,
    elapsed_ms BIGINT DEFAULT 0,
    success TINYINT(1) DEFAULT 1,
    error TEXT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci;

CREATE INDEX idx_connection_executed ON sql_history (connection_id, executed_at DESC);
