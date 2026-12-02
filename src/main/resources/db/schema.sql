-- sihaoran AI MVP schema
CREATE DATABASE IF NOT EXISTS sihaoran_ai
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE sihaoran_ai;

CREATE TABLE IF NOT EXISTS users (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    username        VARCHAR(64)  NOT NULL,
    email           VARCHAR(128) NULL,
    password_hash   VARCHAR(100) NOT NULL,
    status          INT          NOT NULL DEFAULT 1 COMMENT '1=active 0=disabled',
    role            VARCHAR(32)  NOT NULL DEFAULT 'USER' COMMENT 'USER|SUPER_ADMIN',
    token_quota     BIGINT       NOT NULL DEFAULT 3000 COMMENT '总额度',
    token_used      BIGINT       NOT NULL DEFAULT 0 COMMENT '累计已用',
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_users_username (username),
    UNIQUE KEY uk_users_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS conversations (
    id              BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id         BIGINT       NOT NULL,
    title           VARCHAR(200) NOT NULL DEFAULT '新对话',
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    KEY idx_conversations_user_updated (user_id, updated_at DESC),
    CONSTRAINT fk_conversations_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS messages (
    id                BIGINT PRIMARY KEY AUTO_INCREMENT,
    conversation_id   BIGINT       NOT NULL,
    role              VARCHAR(16)  NOT NULL COMMENT 'user|assistant|system',
    content           MEDIUMTEXT   NOT NULL,
    created_at        DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    KEY idx_messages_conversation_id (conversation_id, id),
    CONSTRAINT fk_messages_conversation FOREIGN KEY (conversation_id) REFERENCES conversations (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
