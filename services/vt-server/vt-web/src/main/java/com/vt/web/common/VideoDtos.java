package com.vt.web.common;

import com.vt.application.video.PlayInfoView;
import com.vt.application.video.VideoDetailView;
import com.vt.application.video.VideoSummaryView;
import com.vt.domain.interest.InterestTag;
import com.vt.web.dto.PlayInfo;
import com.vt.web.dto.RejectReason;
import com.vt.web.dto.VideoDetail;
import com.vt.web.dto.VideoSummary;

import java.time.ZoneOffset;
import java.util.List;

/**
 * 视频视图到契约 DTO 的转换。两端共用，避免 user/admin 控制器互相引用。
 */
public final class VideoDtos {

    private VideoDtos() {
    }

    public static VideoSummary summary(VideoSummaryView view) {
        VideoSummary dto = new VideoSummary();
        dto.setPublicId(view.publicId());
        dto.setTitle(view.title());
        dto.setCoverUrl(view.coverUrl());
        dto.setStatus(VideoSummary.StatusEnum.fromValue(view.status().name()));
        dto.setVisibility(VideoSummary.VisibilityEnum.fromValue(view.visibility().name()));
        dto.setDurationMs(view.durationMs());
        dto.setCreatedAt(view.createdAt() == null ? null : view.createdAt().atOffset(ZoneOffset.UTC));
        if (view.rejectReasonCode() != null || view.rejectReasonText() != null) {
            RejectReason reason = new RejectReason();
            reason.setCode(view.rejectReasonCode());
            reason.setText(view.rejectReasonText());
            dto.setRejectReason(reason);
        }
        return dto;
    }

    public static VideoDetail detail(VideoDetailView view) {
        VideoSummaryView summary = view.summary();
        VideoDetail dto = new VideoDetail();
        dto.setPublicId(summary.publicId());
        dto.setTitle(summary.title());
        dto.setCoverUrl(summary.coverUrl());
        dto.setStatus(VideoDetail.StatusEnum.fromValue(summary.status().name()));
        dto.setVisibility(VideoDetail.VisibilityEnum.fromValue(summary.visibility().name()));
        dto.setDurationMs(summary.durationMs());
        dto.setCreatedAt(summary.createdAt() == null ? null : summary.createdAt().atOffset(ZoneOffset.UTC));
        if (summary.rejectReasonCode() != null || summary.rejectReasonText() != null) {
            RejectReason reason = new RejectReason();
            reason.setCode(summary.rejectReasonCode());
            reason.setText(summary.rejectReasonText());
            dto.setRejectReason(reason);
        }
        dto.setDescription(view.description());
        dto.setTags(tags(view.tags()));
        dto.setPlayUrl(view.playUrl());
        dto.setPlayExpiresAt(view.playExpiresAt() == null ? null : view.playExpiresAt().atOffset(ZoneOffset.UTC));
        return dto;
    }

    public static PlayInfo playInfo(PlayInfoView view) {
        PlayInfo dto = new PlayInfo();
        dto.setPlayUrl(view.playUrl());
        dto.setExpiresAt(view.expiresAt().atOffset(ZoneOffset.UTC));
        dto.setDurationMs(view.durationMs());
        dto.setCoverUrl(view.coverUrl());
        return dto;
    }

    public static List<com.vt.web.dto.InterestTag> tags(List<InterestTag> tags) {
        return tags.stream().map(VideoDtos::tag).toList();
    }

    public static com.vt.web.dto.InterestTag tag(InterestTag tag) {
        com.vt.web.dto.InterestTag dto = new com.vt.web.dto.InterestTag();
        dto.setPublicId(tag.publicId());
        dto.setCode(tag.code());
        dto.setName(tag.nameZh());
        dto.setNameEn(tag.nameEn());
        dto.setEnabled(tag.enabled());
        return dto;
    }
}
