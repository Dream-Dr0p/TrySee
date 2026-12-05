-- ═══════════════════════════════════════════════════════════════
-- 视探 · 迭代 0 基线（V1）
-- 只建迭代 0 需要的 5 张表；user / profile / media / conversation
-- 等表随迭代 1+ 以 V2、V3 增量加入。
-- 约定：时间统一 UTC + DATETIME(3)；对外标识为 publicId（ULID）；
--       软删除统一用 deleted_at，不做物理删除。
-- ═══════════════════════════════════════════════════════════════

-- ── 管理端角色 ────────────────────────────────────────────────
CREATE TABLE admin_role
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    code        VARCHAR(32)     NOT NULL COMMENT '角色编码，如 SUPER_ADMIN / REVIEWER',
    name        VARCHAR(64)     NOT NULL COMMENT '角色名称',
    permissions VARCHAR(512)    NOT NULL DEFAULT '' COMMENT '权限点，逗号分隔',
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_role_code (code)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '管理端角色';

-- ── 管理端账号（无注册入口，由种子/超管创建）──────────────────
CREATE TABLE admin_user
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    public_id     CHAR(26)        NOT NULL COMMENT '对外标识 ULID',
    username      VARCHAR(32)     NOT NULL COMMENT '登录名',
    password_hash VARCHAR(100)    NOT NULL COMMENT 'BCrypt（含算法前缀，勿截断）',
    status        VARCHAR(16)     NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / DISABLED',
    token_version INT             NOT NULL DEFAULT 1 COMMENT '改密或强制下线时自增，旧 JWT 立即失效',
    last_login_at DATETIME(3)     NULL COMMENT '最近登录时间',
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_admin_user_public_id (public_id),
    UNIQUE KEY uk_admin_user_username (username)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '管理端账号';

CREATE TABLE admin_user_role
(
    admin_user_id BIGINT UNSIGNED NOT NULL,
    admin_role_id BIGINT UNSIGNED NOT NULL,
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (admin_user_id, admin_role_id),
    KEY idx_admin_user_role_role (admin_role_id),
    CONSTRAINT fk_aur_user FOREIGN KEY (admin_user_id) REFERENCES admin_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_aur_role FOREIGN KEY (admin_role_id) REFERENCES admin_role (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '管理端账号-角色';

-- ── 兴趣词表（标签本身的管理端对象，故带软删除）────────────────
CREATE TABLE interest_tag
(
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id  CHAR(26)        NOT NULL COMMENT '对外标识 ULID',
    code       VARCHAR(32)     NOT NULL COMMENT '稳定编码，前端/推荐用',
    name_zh    VARCHAR(16)     NOT NULL,
    name_en    VARCHAR(32)     NOT NULL DEFAULT '',
    sort       INT             NOT NULL DEFAULT 0 COMMENT '展示排序，小在前',
    enabled    TINYINT(1)      NOT NULL DEFAULT 1 COMMENT '是否可选',
    deleted_at DATETIME(3)     NULL COMMENT '软删除时间，NULL 为未删除',
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_interest_tag_public_id (public_id),
    UNIQUE KEY uk_interest_tag_code (code),
    KEY idx_interest_tag_enabled_sort (enabled, sort)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '兴趣词表';

-- ── 审计日志（管理端所有写操作必须留痕）──────────────────────
CREATE TABLE audit_log
(
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    operator_type    VARCHAR(16)     NOT NULL COMMENT 'ADMIN / SYSTEM',
    operator_id      BIGINT UNSIGNED NULL COMMENT 'internal id，仅留痕用',
    action           VARCHAR(64)     NOT NULL COMMENT '如 INTEREST_CREATE / REVIEW_APPROVE',
    target_type      VARCHAR(32)     NULL COMMENT '对象类型',
    target_public_id CHAR(26)        NULL COMMENT '对象对外标识',
    before_state     JSON            NULL,
    after_state      JSON            NULL,
    ip               VARCHAR(45)     NULL,
    user_agent       VARCHAR(256)    NULL,
    trace_id         VARCHAR(32)     NULL,
    created_at       DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_audit_log_created_at (created_at),
    KEY idx_audit_log_operator (operator_type, operator_id),
    KEY idx_audit_log_target (target_public_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '审计日志';
