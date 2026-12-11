package com.vt.application.interaction;

import com.github.f4b6a3.ulid.UlidCreator;
import com.vt.application.feed.FeedAuthorView;
import com.vt.application.port.FeedSnapshotStore;
import com.vt.application.port.UserDirectory;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.interaction.BehaviorAction;
import com.vt.domain.interaction.BehaviorEventRepository;
import com.vt.domain.interaction.VideoComment;
import com.vt.domain.interaction.VideoCommentRepository;
import com.vt.domain.interaction.VideoLikeRepository;
import com.vt.domain.video.Video;
import com.vt.domain.video.VideoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 互动闭环：点赞、评论、不感兴趣。
 *
 * <p>所有互动接口都先做可见性校验，不可见统一 404，不暴露「存在但无权限」。</p>
 */
@Service
public class VideoInteractionService {

    private static final Logger log = LoggerFactory.getLogger(VideoInteractionService.class);

    private static final int REPLY_PREVIEW_SIZE = 2;

    private final VideoRepository videoRepository;
    private final VideoLikeRepository videoLikeRepository;
    private final VideoCommentRepository videoCommentRepository;
    private final BehaviorEventRepository behaviorEventRepository;
    private final FeedSnapshotStore feedSnapshotStore;
    private final UserDirectory userDirectory;

    public VideoInteractionService(VideoRepository videoRepository, VideoLikeRepository videoLikeRepository,
                                   VideoCommentRepository videoCommentRepository,
                                   BehaviorEventRepository behaviorEventRepository,
                                   FeedSnapshotStore feedSnapshotStore, UserDirectory userDirectory) {
        this.videoRepository = videoRepository;
        this.videoLikeRepository = videoLikeRepository;
        this.videoCommentRepository = videoCommentRepository;
        this.behaviorEventRepository = behaviorEventRepository;
        this.feedSnapshotStore = feedSnapshotStore;
        this.userDirectory = userDirectory;
    }

    @Transactional
    public LikeResultView like(long userId, String videoPublicId) {
        Video video = requireVisible(userId, videoPublicId);
        videoLikeRepository.like(userId, video.id());
        return new LikeResultView(true, likeLevel(videoLikeRepository.countByVideo(video.id())));
    }

    @Transactional
    public LikeResultView unlike(long userId, String videoPublicId) {
        Video video = requireVisible(userId, videoPublicId);
        videoLikeRepository.unlike(userId, video.id());
        return new LikeResultView(false, likeLevel(videoLikeRepository.countByVideo(video.id())));
    }

    public CommentPageView comments(long viewerId, String videoPublicId, Instant afterCreatedAt,
                                    Long afterId, int limit) {
        Video video = requireVisible(viewerId, videoPublicId);
        List<VideoComment> rows = videoCommentRepository.findTopLevelPage(
                video.id(), afterCreatedAt, afterId, limit + 1);
        boolean hasMore = rows.size() > limit;
        List<VideoComment> page = hasMore ? rows.subList(0, limit) : rows;
        if (page.isEmpty()) {
            return new CommentPageView(List.of(), false, null, null);
        }

        Map<Long, FeedAuthorView> authors = authors(page.stream().map(VideoComment::userId).toList());
        List<CommentView> items = new ArrayList<>(page.size());
        for (VideoComment comment : page) {
            List<VideoComment> replies = videoCommentRepository.findReplies(comment.id(), REPLY_PREVIEW_SIZE);
            Map<Long, FeedAuthorView> replyAuthors = authors(replies.stream().map(VideoComment::userId).toList());
            Map<Long, FeedAuthorView> merged = new HashMap<>(authors);
            merged.putAll(replyAuthors);
            List<CommentView> replyViews = replies.stream()
                    .map(reply -> toView(reply, merged, comment.publicId(), List.of(), 0))
                    .toList();
            items.add(toView(comment, merged, null, replyViews,
                    videoCommentRepository.countReplies(comment.id())));
        }

        VideoComment last = page.get(page.size() - 1);
        return new CommentPageView(items, hasMore, last.createdAt(), last.id());
    }

    @Transactional
    public CommentView createComment(long userId, String videoPublicId, String content,
                                     String parentCommentPublicId) {
        Video video = requireVisible(userId, videoPublicId);
        Long parentId = null;
        if (parentCommentPublicId != null && !parentCommentPublicId.isBlank()) {
            VideoComment parent = videoCommentRepository.findByPublicId(parentCommentPublicId)
                    .orElseThrow(() -> new DomainException(DomainError.COMMENT_INVALID, "父评论不存在"));
            VideoComment.requireReplyTarget(parent, video.id());
            parentId = parent.id();
        }
        VideoComment comment = VideoComment.create(UlidCreator.getUlid().toString(), video.id(), userId,
                parentId, content);
        VideoComment saved = videoCommentRepository.create(comment);
        recordBehaviorQuietly(userId, video.id(), BehaviorAction.COMMENT);
        return toView(saved, authors(List.of(userId)), parentCommentPublicId, List.of(), 0);
    }

    @Transactional
    public void deleteComment(long userId, String commentPublicId) {
        VideoComment comment = videoCommentRepository.findByPublicId(commentPublicId)
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
        comment.deleteBy(userId);
        videoCommentRepository.update(comment);
        if (comment.parentId() == null) {
            videoCommentRepository.deleteReplies(comment.id());
        }
    }

    /** 不感兴趣：写行为事件 + 删该用户全部快照，保证立即生效且换会话不再出现。 */
    @Transactional
    public void markNotInterested(long userId, String videoPublicId, String reasonCode) {
        Video video = requireVisible(userId, videoPublicId);
        behaviorEventRepository.record(userId, video.id(), BehaviorAction.NOT_INTERESTED, reasonCode);
        feedSnapshotStore.deleteByViewer(userId);
    }

    private void recordBehaviorQuietly(long userId, long videoId, BehaviorAction action) {
        try {
            behaviorEventRepository.record(userId, videoId, action, null);
        } catch (RuntimeException ex) {
            log.warn("行为事件写入失败，userId={} videoId={} action={}", userId, videoId, action, ex);
        }
    }

    private Map<Long, FeedAuthorView> authors(List<Long> userIds) {
        Map<Long, FeedAuthorView> map = new HashMap<>();
        for (UserDirectory.AuthorView author : userDirectory.findByIds(userIds.stream().distinct().toList())) {
            String avatarUrl = author.avatarVersion() == null ? null
                    : "/api/v1/user/avatar/" + author.publicId() + "?v=" + author.avatarVersion();
            map.put(author.userId(), new FeedAuthorView(author.publicId(), author.nickname(), avatarUrl));
        }
        return map;
    }

    private static CommentView toView(VideoComment comment, Map<Long, FeedAuthorView> authors,
                                      String parentPublicId, List<CommentView> replies, int replyCount) {
        FeedAuthorView author = authors.get(comment.userId());
        if (author == null) {
            author = new FeedAuthorView(null, "", null);
        }
        return new CommentView(comment.publicId(), author, comment.content(), comment.createdAt(),
                parentPublicId, replies, replyCount);
    }

    private Video requireVisible(long viewerId, String publicId) {
        return videoRepository.findByPublicId(publicId)
                .filter(video -> !video.deleted())
                .filter(video -> video.isPlayableBy(viewerId))
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
    }

    private static String likeLevel(long count) {
        if (count >= 1000) {
            return "HIGH";
        }
        if (count >= 100) {
            return "MEDIUM";
        }
        if (count >= 10) {
            return "LOW";
        }
        return "NONE";
    }
}
