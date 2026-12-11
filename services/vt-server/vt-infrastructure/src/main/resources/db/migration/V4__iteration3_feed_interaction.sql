-- ═══════════════════════════════════════════════════════════════
-- 视探 · 迭代 3（V4）：推荐流、曝光、点赞、评论、行为事件
-- 约定：时间 UTC + DATETIME(3)；对外标识 publicId（ULID）；
--       曝光去重依赖生成列 + 唯一键，跨天允许重复曝光。
-- ═══════════════════════════════════════════════════════════════

-- ── video 补真实发布时间（新鲜度与最近发布排序）──────────────
ALTER TABLE video
    ADD COLUMN published_at DATETIME(3) NULL COMMENT '首次审核通过为 PUBLISHED/APPROVED 的时间' AFTER status,
    ADD KEY idx_video_feed (status, visibility, published_at);

-- 历史已发布视频回填，避免上线后全部按「无发布时间」排在末尾
UPDATE video
SET published_at = COALESCE(updated_at, created_at)
WHERE status IN ('PUBLISHED', 'APPROVED')
  AND published_at IS NULL;

-- ── 视频点赞（幂等：唯一键兜底）──────────────────────────────
CREATE TABLE video_like
(
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id    BIGINT UNSIGNED NOT NULL,
    video_id   BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_video_like_user_video (user_id, video_id),
    KEY idx_video_like_video (video_id),
    CONSTRAINT fk_video_like_user FOREIGN KEY (user_id) REFERENCES `user` (id),
    CONSTRAINT fk_video_like_video FOREIGN KEY (video_id) REFERENCES video (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '视频点赞';

-- ── 视频评论（一级 + 回复一级，软删不审核）───────────────────
CREATE TABLE video_comment
(
    id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id  CHAR(26)        NOT NULL,
    video_id   BIGINT UNSIGNED NOT NULL,
    user_id    BIGINT UNSIGNED NOT NULL,
    parent_id  BIGINT UNSIGNED NULL COMMENT '回复的父评论，一级评论为空',
    content    VARCHAR(500)    NOT NULL,
    status     VARCHAR(16)     NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / DELETED',
    created_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_video_comment_public_id (public_id),
    KEY idx_video_comment_video_created (video_id, created_at),
    KEY idx_video_comment_parent (parent_id, created_at),
    CONSTRAINT fk_video_comment_video FOREIGN KEY (video_id) REFERENCES video (id) ON DELETE CASCADE,
    CONSTRAINT fk_video_comment_user FOREIGN KEY (user_id) REFERENCES `user` (id),
    CONSTRAINT fk_video_comment_parent FOREIGN KEY (parent_id) REFERENCES video_comment (id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '视频评论';

-- ── 用户行为事件（不感兴趣 / 曝光 / 评论）────────────────────
CREATE TABLE user_behavior_event
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id     BIGINT UNSIGNED NOT NULL,
    video_id    BIGINT UNSIGNED NOT NULL,
    action      VARCHAR(24)     NOT NULL COMMENT 'NOT_INTERESTED / FEED_EXPOSURE / COMMENT',
    reason_code VARCHAR(32)     NULL,
    created_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_behavior_user_action (user_id, action, video_id),
    KEY idx_behavior_user_created (user_id, created_at),
    CONSTRAINT fk_behavior_user FOREIGN KEY (user_id) REFERENCES `user` (id),
    CONSTRAINT fk_behavior_video FOREIGN KEY (video_id) REFERENCES video (id) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '用户行为事件';

-- ── 推荐曝光（唯一键按天去重，跨天允许重复）──────────────────
CREATE TABLE recommendation_exposure
(
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    viewer_id   BIGINT UNSIGNED NOT NULL,
    video_id    BIGINT UNSIGNED NOT NULL,
    author_id   BIGINT UNSIGNED NOT NULL,
    session_id  VARCHAR(64)     NOT NULL,
    exposed_at  DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    exposed_day DATE GENERATED ALWAYS AS (DATE(exposed_at)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_exposure_viewer_video_day (viewer_id, video_id, exposed_day),
    KEY idx_exposure_author_day (author_id, exposed_day)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci COMMENT '推荐曝光';
