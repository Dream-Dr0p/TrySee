-- ═══════════════════════════════════════════════════════════════
-- 视探 · 迭代 2（V3）：视频、标签、转码任务、人工审核
-- 约定：时间 UTC + DATETIME(3)；对外标识 publicId（ULID）；
--       媒体对象 key 全部由服务端生成，前端不得提交。
-- ═══════════════════════════════════════════════════════════════

-- ── 视频 ─────────────────────────────────────────────────────
CREATE TABLE video
(
    id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id          CHAR(26)        NOT NULL COMMENT '对外标识 ULID',
    user_id            BIGINT UNSIGNED NOT NULL COMMENT '作者',
    title              VARCHAR(60)     NOT NULL,
    description        VARCHAR(500)    NULL,
    visibility         VARCHAR(16)     NOT NULL COMMENT 'PUBLIC / PRIVATE',
    status             VARCHAR(24)     NOT NULL COMMENT '见迭代2清单 §5 状态机',
    original_key       VARCHAR(255)    NOT NULL COMMENT '原始文件对象 key',
    play_key           VARCHAR(255)    NULL COMMENT '720p 转码产物 key',
    cover_key          VARCHAR(255)    NULL COMMENT '封面 key（用户上传或抽帧）',
    duration_ms        INT             NULL COMMENT 'ffprobe 读出的时长',
    size_bytes         BIGINT          NULL COMMENT '原始文件字节数',
    reject_reason_code VARCHAR(32)     NULL,
    reject_reason_text VARCHAR(200)    NULL,
    deleted_at         DATETIME(3)     NULL,
    created_at         DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at         DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_video_public_id (public_id),
    KEY idx_video_user_created (user_id, created_at),
    KEY idx_video_status_created (status, created_at),
    CONSTRAINT fk_video_user FOREIGN KEY (user_id) REFERENCES `user` (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '视频';

-- ── 视频兴趣标签（全量覆盖写）────────────────────────────────
CREATE TABLE video_tag
(
    video_id   BIGINT UNSIGNED NOT NULL,
    tag_id     BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (video_id, tag_id),
    KEY idx_video_tag_tag (tag_id),
    CONSTRAINT fk_video_tag_video FOREIGN KEY (video_id) REFERENCES video (id) ON DELETE CASCADE,
    CONSTRAINT fk_video_tag_tag FOREIGN KEY (tag_id) REFERENCES interest_tag (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '视频兴趣标签';

-- ── 转码任务（一个视频一行，重试复用）────────────────────────
CREATE TABLE transcode_task
(
    id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    video_id      BIGINT UNSIGNED NOT NULL COMMENT '一个视频一行，重试复用',
    status        VARCHAR(16)     NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / RUNNING / SUCCEEDED / FAILED_PERMANENT',
    attempts      INT             NOT NULL DEFAULT 0,
    next_retry_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    owner         VARCHAR(64)     NULL COMMENT '抢占实例标识，崩溃恢复用',
    error         VARCHAR(2048)   NULL COMMENT 'ffmpeg/ffprobe stderr 前 2KB',
    created_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at    DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_transcode_task_video (video_id),
    KEY idx_transcode_task_poll (status, next_retry_at),
    CONSTRAINT fk_transcode_task_video FOREIGN KEY (video_id) REFERENCES video (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '转码任务';

-- ── 视频审核记录（单管理员签批）──────────────────────────────
CREATE TABLE video_review
(
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    video_id          BIGINT UNSIGNED NOT NULL,
    reviewer_admin_id BIGINT UNSIGNED NOT NULL,
    action            VARCHAR(16)     NOT NULL COMMENT 'APPROVE / REJECT / OFFLINE',
    reason_code       VARCHAR(32)     NULL,
    reason_text       VARCHAR(200)    NULL,
    before_status     VARCHAR(24)     NOT NULL,
    after_status      VARCHAR(24)     NOT NULL,
    created_at        DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_video_review_video (video_id, created_at),
    KEY idx_video_review_admin (reviewer_admin_id, created_at),
    CONSTRAINT fk_video_review_video FOREIGN KEY (video_id) REFERENCES video (id),
    CONSTRAINT fk_video_review_admin FOREIGN KEY (reviewer_admin_id) REFERENCES admin_user (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '视频审核记录';
