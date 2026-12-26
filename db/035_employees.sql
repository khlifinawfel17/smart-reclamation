CREATE TABLE IF NOT EXISTS employee_profiles (
    user_id BIGINT PRIMARY KEY,
    first_name VARCHAR(45) NOT NULL,
    last_name VARCHAR(45) NOT NULL,
    phone VARCHAR(20),
    FOREIGN KEY (user_id) REFERENCES app_users(id)
);
CREATE TABLE IF NOT EXISTS employee_audit (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    employee_id BIGINT NOT NULL,
    admin_id BIGINT NOT NULL,
    operation VARCHAR(20) NOT NULL,
    occurred_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    FOREIGN KEY (employee_id) REFERENCES app_users(id),
    FOREIGN KEY (admin_id) REFERENCES app_users(id)
);
