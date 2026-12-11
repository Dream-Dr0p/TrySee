package com.vt.web.common;

import com.vt.application.feed.FeedAuthorView;
import com.vt.application.feed.FeedCardView;
import com.vt.application.interaction.CommentView;
import com.vt.application.interaction.LikeResultView;
import com.vt.domain.feed.FeedTag;
import com.vt.web.dto.FeedAuthor;
import com.vt.web.dto.FeedCard;
import com.vt.web.dto.LikeResult;
import com.vt.web.dto.RecommendProfile;
import com.vt.web.dto.VideoComment;

import java.time.ZoneOffset;
import java.util.List;

/**
 * 推荐流与互动视图到契约 DTO 的转换。中文文案由前端映射，后端只给 key 与参数。
 */
public final class FeedDtos {

    private FeedDtos() {
    }

    public static FeedAuthor author(FeedAuthorView view) {
        FeedAuthor dto = new FeedAuthor();
        dto.setPublicId(view.publicId());
        dto.setNickname(view.nickname());
        dto.setAvatarUrl(view.avatarUrl());
        return dto;
    }

    public static FeedCard card(FeedCardView view) {
        FeedCard dto = new FeedCard();
        dto.setVideoPublicId(view.videoPublicId());
        dto.setPlayUrl(view.playUrl());
        dto.setCoverUrl(view.coverUrl());
        dto.setDurationMs(view.durationMs());
        dto.setAuthor(author(view.author()));
        dto.setTags(view.tags().stream().map(FeedDtos::tag).toList());
        dto.setReasonKey(view.reasonKey());
        dto.setReasonParams(view.reasonParams());
        dto.setLikeLevel(FeedCard.LikeLevelEnum.fromValue(view.likeLevel()));
        dto.setLiked(view.liked());
        dto.setCommentCount((int) view.commentCount());
        dto.setRecommendToken(view.recommendToken());
        return dto;
    }

    public static VideoComment comment(CommentView view) {
        VideoComment dto = new VideoComment();
        dto.setPublicId(view.publicId());
        dto.setAuthor(author(view.author()));
        dto.setContent(view.content());
        dto.setCreatedAt(view.createdAt() == null ? null : view.createdAt().atOffset(ZoneOffset.UTC));
        dto.setParentPublicId(view.parentPublicId());
        dto.setReplies(replies(view.replies()));
        dto.setReplyCount(view.replyCount());
        return dto;
    }

    public static LikeResult likeResult(LikeResultView view) {
        LikeResult dto = new LikeResult();
        dto.setLiked(view.liked());
        dto.setLikeLevel(LikeResult.LikeLevelEnum.fromValue(view.likeLevel()));
        return dto;
    }

    public static RecommendProfile profile(FeedAuthorView view) {
        RecommendProfile dto = new RecommendProfile();
        dto.setPublicId(view.publicId());
        dto.setNickname(view.nickname());
        dto.setAvatarUrl(view.avatarUrl());
        return dto;
    }

    private static List<VideoComment> replies(List<CommentView> views) {
        return views == null ? List.of() : views.stream().map(FeedDtos::comment).toList();
    }

    private static com.vt.web.dto.InterestTag tag(FeedTag tag) {
        com.vt.web.dto.InterestTag dto = new com.vt.web.dto.InterestTag();
        dto.setPublicId(tag.publicId());
        dto.setCode(tag.code());
        dto.setName(tag.nameZh());
        dto.setNameEn(tag.nameEn());
        dto.setEnabled(tag.enabled());
        return dto;
    }
}
