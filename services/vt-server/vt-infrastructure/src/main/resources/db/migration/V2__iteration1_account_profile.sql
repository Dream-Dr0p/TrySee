-- ═══════════════════════════════════════════════════════════════
-- 视探 · 迭代 1（V2）：账号、资料、兴趣、头像、站内信
-- 约定：时间 UTC + DATETIME(3)；对外标识 publicId（ULID）；
--       头像只存数据库字节，不存任何外链 URL。
-- ═══════════════════════════════════════════════════════════════

-- ── 用户（登录即注册）────────────────────────────────────────
CREATE TABLE `user`
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id     CHAR(26)        NOT NULL COMMENT '对外标识 ULID',
    phone_hash    CHAR(64)        NOT NULL COMMENT 'HMAC-SHA256(手机号)，登录查找与唯一约束',
    phone_cipher  VARCHAR(255)    NOT NULL COMMENT 'AES-GCM 密文，仅发短信时解密',
    nickname      VARCHAR(32)     NOT NULL DEFAULT '' COMMENT '不唯一',
    bio           VARCHAR(200)    NULL,
    status        TINYINT         NOT NULL DEFAULT 0 COMMENT '0 正常 / 1 封禁',
    token_version INT             NOT NULL DEFAULT 0 COMMENT '递增即全端登出',
    deleted_at    DATETIME(3)     NULL,
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_public_id (public_id),
    UNIQUE KEY uk_user_phone_hash (phone_hash)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '用户';

-- ── 用户兴趣（全量覆盖写）────────────────────────────────────
CREATE TABLE user_interest
(
    user_id    BIGINT UNSIGNED NOT NULL,
    tag_id     BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (user_id, tag_id),
    KEY idx_user_interest_tag (tag_id),
    CONSTRAINT fk_user_interest_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE,
    CONSTRAINT fk_user_interest_tag FOREIGN KEY (tag_id) REFERENCES interest_tag (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '用户兴趣';

-- ── 头像（字节入库，禁止外链）────────────────────────────────
CREATE TABLE user_avatar
(
    user_id    BIGINT UNSIGNED NOT NULL COMMENT '与 user.id 一对一',
    image_jpeg MEDIUMBLOB      NOT NULL COMMENT '服务端重编码后的 JPEG 字节（已剥离 EXIF）',
    sha256     CHAR(64)        NOT NULL COMMENT '存储字节摘要，用于 ETag 与 URL 版本号',
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_avatar_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '用户头像（字节入库，不存 URL）';

-- ── 站内信（提前建，迭代 5 才用）──────────────────────────────
CREATE TABLE notification
(
    id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id    CHAR(26)        NOT NULL,
    user_id      BIGINT UNSIGNED NOT NULL,
    type         VARCHAR(32)     NOT NULL COMMENT 'SYSTEM / REVIEW_RESULT / ...',
    title        VARCHAR(64)     NOT NULL,
    body         VARCHAR(500)    NOT NULL,
    payload_json JSON            NULL COMMENT '跳转参数等',
    read_at      DATETIME(3)     NULL,
    created_at   DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_public_id (public_id),
    KEY idx_notification_user_time (user_id, created_at),
    CONSTRAINT fk_notification_user FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '站内信';
