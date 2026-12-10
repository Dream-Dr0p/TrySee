package com.vt.web.user;

import com.vt.application.video.PlayInfoView;
import com.vt.application.video.UploadTicket;
import com.vt.application.video.VideoDetailView;
import com.vt.application.video.VideoPageResult;
import com.vt.application.video.VideoQueryService;
import com.vt.application.video.VideoSummaryView;
import com.vt.application.video.VideoUploadService;
import com.vt.web.api.UserVideoApi;
import com.vt.web.common.BizException;
import com.vt.web.common.CursorCodec;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.CreateVideoRequest;
import com.vt.web.dto.PlainResponse;
import com.vt.web.dto.PlayInfoResponse;
import com.vt.web.dto.UploadUrl;
import com.vt.web.dto.UploadUrlRequest;
import com.vt.web.dto.UploadUrlResponse;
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
 * 用户端视频：创建、上传凭证、complete、我的视频、播放鉴权、软删除。
 */
@RestController
public class UserVideoController implements UserVideoApi {

    private final VideoUploadService videoUploadService;
    private final VideoQueryService videoQueryService;
    private final CursorCodec cursorCodec;

    public UserVideoController(VideoUploadService videoUploadService, VideoQueryService videoQueryService,
                               CursorCodec cursorCodec) {
        this.videoUploadService = videoUploadService;
        this.videoQueryService = videoQueryService;
        this.cursorCodec = cursorCodec;
    }

    @Override
    public ResponseEntity<VideoResponse> createVideo(CreateVideoRequest request) {
        VideoSummaryView view = videoUploadService.create(currentUserId(), request.getTitle(),
                request.getDescription(), request.getVisibility().getValue(), request.getTagPublicIds());
        VideoResponse response = new VideoResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(com.vt.web.common.VideoDtos.summary(view));
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<VideoPageResponse> listMyVideos(String cursor, Integer limit) {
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

        VideoPageResult result = videoQueryService.page(currentUserId(), afterCreatedAt, afterId, pageSize);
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
    public ResponseEntity<UploadUrlResponse> createVideoUploadUrl(String publicId, UploadUrlRequest request) {
        UploadTicket ticket = videoUploadService.createUploadUrl(currentUserId(), publicId,
                request.getKind().getValue(), request.getSize(), request.getContentType());

        UploadUrl uploadUrl = new UploadUrl();
        uploadUrl.setUrl(ticket.url());
        uploadUrl.setFields(ticket.fields());
        uploadUrl.setObjectKey(ticket.objectKey());
        uploadUrl.setExpiresAt(ticket.expiresAt().atOffset(java.time.ZoneOffset.UTC));

        UploadUrlResponse response = new UploadUrlResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(uploadUrl);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<VideoResponse> completeVideoUpload(String publicId) {
        VideoSummaryView view = videoUploadService.complete(currentUserId(), publicId);
        VideoResponse response = new VideoResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(com.vt.web.common.VideoDtos.summary(view));
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<VideoDetailResponse> getMyVideo(String publicId) {
        VideoDetailView view = videoQueryService.detail(currentUserId(), publicId);
        VideoDetailResponse response = new VideoDetailResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(com.vt.web.common.VideoDtos.detail(view));
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<PlainResponse> deleteMyVideo(String publicId) {
        videoQueryService.delete(currentUserId(), publicId);
        PlainResponse response = new PlainResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<PlayInfoResponse> getMyVideoPlayInfo(String publicId) {
        PlayInfoView view = videoQueryService.playInfo(currentUserId(), publicId);
        PlayInfoResponse response = new PlayInfoResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(com.vt.web.common.VideoDtos.playInfo(view));
        return ResponseEntity.ok(response);
    }

    private long currentUserId() {
        return currentPrincipal().id();
    }

    private AuthPrincipal currentPrincipal() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }
}
