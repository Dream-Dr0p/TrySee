package com.vt.application.video;

import java.time.Instant;
import java.util.List;

import com.vt.domain.interest.InterestTag;

/**
 * 视频详情视图。playUrl 仅在可播（作者本人）或管理端预览时返回。
 */
public record VideoDetailView(VideoSummaryView summary, String description, List<InterestTag> tags,
                              String playUrl, Instant playExpiresAt) {
}
