package com.vt.web.user;

import com.vt.application.interaction.CommentPageView;
import com.vt.application.interaction.CommentView;
import com.vt.application.interaction.LikeResultView;
import com.vt.application.interaction.VideoInteractionService;
import com.vt.web.api.UserInteractionApi;
import com.vt.web.common.BizException;
import com.vt.web.common.CursorCodec;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.FeedDtos;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.CommentPage;
import com.vt.web.dto.CommentPageResponse;
import com.vt.web.dto.CommentResponse;
import com.vt.web.dto.CreateCommentRequest;
import com.vt.web.dto.LikeResultResponse;
import com.vt.web.dto.PlainResponse;
import com.vt.web.security.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * 互动接口：点赞、评论与删除。不可见视频统一 404，不暴露「存在但无权限」。
 */
@RestController
public class UserInteractionController implements UserInteractionApi {

    private final VideoInteractionService videoInteractionService;
    private final CursorCodec cursorCodec;

    public UserInteractionController(VideoInteractionService videoInteractionService, CursorCodec cursorCodec) {
        this.videoInteractionService = videoInteractionService;
        this.cursorCodec = cursorCodec;
    }

    @Override
    public ResponseEntity<LikeResultResponse> likeVideo(String publicId) {
        return likeResponse(videoInteractionService.like(currentUserId(), publicId));
    }

    @Override
    public ResponseEntity<LikeResultResponse> unlikeVideo(String publicId) {
        return likeResponse(videoInteractionService.unlike(currentUserId(), publicId));
    }

    @Override
    public ResponseEntity<CommentPageResponse> listVideoComments(String publicId, String cursor, Integer limit) {
        int pageSize = limit == null || limit <= 0 ? 20 : limit;
        Instant afterCreatedAt = null;
        Long afterId = null;
        if (cursor != null && !cursor.isBlank()) {
            CursorCodec.Cursor decoded = cursorCodec.decode(cursor);
            try {
                afterCreatedAt = Instant.ofEpochMilli(Long.parseLong(decoded.sortKey()));
                afterId = Long.valueOf(decoded.id());
            } catch (NumberFormatException ex) {
                throw new BizException(ErrorCode.PARAM_INVALID, "游标格式错误");
            }
        }

        CommentPageView view = videoInteractionService.comments(currentUserId(), publicId,
                afterCreatedAt, afterId, pageSize);

        CommentPage page = new CommentPage();
        page.setItems(view.items().stream().map(FeedDtos::comment).toList());
        page.setHasMore(view.hasMore());
        if (view.hasMore() && view.nextCreatedAt() != null && view.nextId() != null) {
            page.setNextCursor(cursorCodec.encode(String.valueOf(view.nextCreatedAt().toEpochMilli()),
                    String.valueOf(view.nextId())));
        }

        CommentPageResponse response = new CommentPageResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(page);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<CommentResponse> createVideoComment(String publicId, CreateCommentRequest request) {
        CommentView view = videoInteractionService.createComment(currentUserId(), publicId,
                request.getContent(), request.getParentCommentPublicId());
        CommentResponse response = new CommentResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(FeedDtos.comment(view));
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<PlainResponse> deleteVideoComment(String publicId) {
        videoInteractionService.deleteComment(currentUserId(), publicId);
        PlainResponse response = new PlainResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        return ResponseEntity.ok(response);
    }

    private ResponseEntity<LikeResultResponse> likeResponse(LikeResultView view) {
        LikeResultResponse response = new LikeResultResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(FeedDtos.likeResult(view));
        return ResponseEntity.ok(response);
    }

    private long currentUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal.id();
    }
}
