-- MyWellness schema
CREATE DATABASE IF NOT EXISTS mywellness;
USE mywellness;

CREATE TABLE IF NOT EXISTS users (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(100) NOT NULL,
  email VARCHAR(190) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS wellness_logs (
  log_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  log_date DATE NOT NULL,
  mood TINYINT NOT NULL CHECK (mood BETWEEN 1 AND 5),
  stress_level INT NULL,
  activity VARCHAR(120) NOT NULL,
  activity_duration INT NULL,
  notes TEXT,
  sleep_hours DECIMAL(4,2) NULL,
  height_cm DECIMAL(5,2) NULL,
  weight_kg DECIMAL(5,2) NULL,
  bmi DECIMAL(5,2) NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_user_date (user_id, log_date),
  CONSTRAINT fk_wellness_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS contact_messages (
  message_id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(190) NOT NULL,
  message TEXT NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Goals for goal-setting feature
CREATE TABLE IF NOT EXISTS goals (
  goal_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL,
  goal_name VARCHAR(200) NOT NULL,
  target_value DECIMAL(10,2) NOT NULL,
  progress DECIMAL(10,2) NOT NULL DEFAULT 0,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_goals_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Community support messages (anonymous optional)
CREATE TABLE IF NOT EXISTS community_posts (
  post_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NULL,
  author VARCHAR(120) NULL,
  content VARCHAR(500) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_comm_created (created_at),
  CONSTRAINT fk_comm_user FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Backwards-compatibility when the base tables already exist
-- (Run these manually if upgrading an existing DB)
-- ALTER TABLE wellness_logs ADD COLUMN activity_duration INT NULL;
-- ALTER TABLE wellness_logs ADD COLUMN sleep_hours DECIMAL(4,2) NULL;
-- ALTER TABLE wellness_logs ADD COLUMN height_cm DECIMAL(5,2) NULL;
-- ALTER TABLE wellness_logs ADD COLUMN weight_kg DECIMAL(5,2) NULL;
-- ALTER TABLE wellness_logs ADD COLUMN bmi DECIMAL(5,2) NULL;
-- ALTER TABLE wellness_logs ADD COLUMN stress_level INT NULL AFTER mood;
