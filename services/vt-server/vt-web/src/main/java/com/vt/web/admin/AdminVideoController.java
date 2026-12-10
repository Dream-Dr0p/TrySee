package com.vt.web.admin;

import com.vt.application.video.VideoDetailView;
import com.vt.application.video.VideoPageResult;
import com.vt.application.video.VideoReviewService;
import com.vt.application.video.VideoSummaryView;
import com.vt.web.api.AdminVideoApi;
import com.vt.web.common.BizException;
import com.vt.web.common.CursorCodec;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.OfflineVideoRequest;
import com.vt.web.dto.RejectVideoRequest;
import com.vt.web.dto.VideoDetailResponse;
import com.vt.web.dto.VideoPage;
import com.vt.web.dto.VideoPageResponse;
import com.vt.web.dto.VideoResponse;
import com.vt.web.security.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * 管理端审核：待审队列、审核详情（含 120 秒预览）、通过、拒绝、下架。
 *
 * <p>每次动作写 video_review 与 audit_log；二次确认由管理端前端负责。</p>
 */
@RestController
public class AdminVideoController implements AdminVideoApi {

    private final VideoReviewService videoReviewService;
    private final CursorCodec cursorCodec;

    public AdminVideoController(VideoReviewService videoReviewService, CursorCodec cursorCodec) {
        this.videoReviewService = videoReviewService;
        this.cursorCodec = cursorCodec;
    }

    @Override
    public ResponseEntity<VideoPageResponse> listReviewVideos(String cursor, Integer limit) {
        int pageSize = limit == null ? 20 : limit;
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

        VideoPageResult result = videoReviewService.queue(afterCreatedAt, afterId, pageSize);
        VideoPage page = new VideoPage();
        page.setItems(result.items().stream().map(com.vt.web.common.VideoDtos::summary).toList());
        page.setHasMore(result.hasMore());
        if (result.hasMore() && result.nextCreatedAt() != null && result.nextId() != null) {
            page.setNextCursor(cursorCodec.encode(
                    String.valueOf(result.nextCreatedAt().toEpochMilli()), String.valueOf(result.nextId())));
        }

        VideoPageResponse response = new VideoPageResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(page);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<VideoDetailResponse> getReviewVideo(String publicId) {
        VideoDetailView view = videoReviewService.detail(publicId);
        VideoDetailResponse response = new VideoDetailResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(com.vt.web.common.VideoDtos.detail(view));
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<VideoResponse> approveVideo(String publicId) {
        return videoResponse(videoReviewService.approve(currentAdminId(), publicId));
    }

    @Override
    public ResponseEntity<VideoResponse> rejectVideo(String publicId, RejectVideoRequest request) {
        return videoResponse(videoReviewService.reject(currentAdminId(), publicId,
                request.getReasonCode().getValue(), request.getReasonText()));
    }

    @Override
    public ResponseEntity<VideoResponse> offlineVideo(String publicId, OfflineVideoRequest request) {
        return videoResponse(videoReviewService.offline(currentAdminId(), publicId, request.getReasonText()));
    }

    private ResponseEntity<VideoResponse> videoResponse(VideoSummaryView view) {
        VideoResponse response = new VideoResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(com.vt.web.common.VideoDtos.summary(view));
        return ResponseEntity.ok(response);
    }

    private long currentAdminId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal.id();
    }
}
