package com.vt.web.user;

import com.vt.application.feed.FeedPageView;
import com.vt.application.feed.FeedService;
import com.vt.application.interaction.VideoInteractionService;
import com.vt.web.api.UserFeedApi;
import com.vt.web.common.BizException;
import com.vt.web.common.CursorCodec;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.FeedDtos;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.FeedPage;
import com.vt.web.dto.FeedPageResponse;
import com.vt.web.dto.NotInterestedRequest;
import com.vt.web.dto.PlainResponse;
import com.vt.web.security.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

/**
 * 推荐流：无 cursor 建新快照，有 cursor 读快照翻页；快照过期返回 410 + 4100。
 */
@RestController
public class UserFeedController implements UserFeedApi {

    private final FeedService feedService;
    private final VideoInteractionService videoInteractionService;
    private final CursorCodec cursorCodec;

    public UserFeedController(FeedService feedService, VideoInteractionService videoInteractionService,
                              CursorCodec cursorCodec) {
        this.feedService = feedService;
        this.videoInteractionService = videoInteractionService;
        this.cursorCodec = cursorCodec;
    }

    @Override
    public ResponseEntity<FeedPageResponse> getFeed(String cursor, Integer limit) {
        AuthPrincipal principal = currentPrincipal();
        int pageSize = limit == null ? 0 : limit;

        FeedPageView view;
        if (cursor == null || cursor.isBlank()) {
            view = feedService.refresh(principal.id(), principal.publicId(), pageSize);
        } else {
            CursorCodec.Cursor decoded = cursorCodec.decode(cursor);
            int offset;
            try {
                offset = Integer.parseInt(decoded.sortKey());
            } catch (NumberFormatException ex) {
                throw new BizException(ErrorCode.PARAM_INVALID, "游标格式错误");
            }
            view = feedService.page(principal.id(), principal.publicId(), decoded.id(), offset, pageSize);
        }

        FeedPage page = new FeedPage();
        page.setItems(view.items().stream().map(FeedDtos::card).toList());
        page.setHasMore(view.hasMore());
        page.setSessionId(view.sessionId());
        if (view.nextCursor() != null) {
            page.setNextCursor(cursorCodec.encode(view.nextCursor(), view.sessionId()));
        }

        FeedPageResponse response = new FeedPageResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(page);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<PlainResponse> markFeedNotInterested(NotInterestedRequest request) {
        videoInteractionService.markNotInterested(currentUserId(), request.getVideoPublicId(),
                request.getReasonCode());
        PlainResponse response = new PlainResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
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
