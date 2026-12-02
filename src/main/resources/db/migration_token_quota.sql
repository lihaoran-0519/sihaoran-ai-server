-- 生产库增量：超管角色 + Token 配额
USE sihaoran_ai;

ALTER TABLE users
  ADD COLUMN role VARCHAR(32) NOT NULL DEFAULT 'USER' COMMENT 'USER|SUPER_ADMIN' AFTER status,
  ADD COLUMN token_quota BIGINT NOT NULL DEFAULT 3000 COMMENT '总额度' AFTER role,
  ADD COLUMN token_used BIGINT NOT NULL DEFAULT 0 COMMENT '累计已用' AFTER token_quota;

UPDATE users SET role = 'SUPER_ADMIN', token_quota = 1000000 WHERE username = 'lihaoran';
