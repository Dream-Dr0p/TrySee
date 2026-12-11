package com.vt.web.user;

import com.vt.application.feed.FeedAuthorView;
import com.vt.application.feed.RecommendProfileService;
import com.vt.web.api.UserRecommendProfileApi;
import com.vt.web.common.BizException;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.FeedDtos;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.RecommendProfileResponse;
import com.vt.web.security.AuthPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RestController;

/**
 * 推荐令牌换取作者最小公开资料；令牌校验失败返回 7001。
 */
@RestController
public class UserRecommendProfileController implements UserRecommendProfileApi {

    private final RecommendProfileService recommendProfileService;

    public UserRecommendProfileController(RecommendProfileService recommendProfileService) {
        this.recommendProfileService = recommendProfileService;
    }

    @Override
    public ResponseEntity<RecommendProfileResponse> getRecommendProfile(String recommendToken) {
        FeedAuthorView view = recommendProfileService.profile(currentPrincipal().publicId(), recommendToken);
        RecommendProfileResponse response = new RecommendProfileResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(FeedDtos.profile(view));
        return ResponseEntity.ok(response);
    }

    private AuthPrincipal currentPrincipal() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthPrincipal principal)) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }
}
