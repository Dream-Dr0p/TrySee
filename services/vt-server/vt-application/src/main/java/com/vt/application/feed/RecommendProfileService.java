package com.vt.application.feed;

import com.vt.application.port.RecommendTokenCodec;
import com.vt.application.port.UserDirectory;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import org.springframework.stereotype.Service;

/**
 * 凭推荐令牌读取作者最小公开资料。令牌不含手机号与内部主键，校验失败一律 7001。
 */
@Service
public class RecommendProfileService {

    private final RecommendTokenCodec recommendTokenCodec;
    private final UserDirectory userDirectory;

    public RecommendProfileService(RecommendTokenCodec recommendTokenCodec, UserDirectory userDirectory) {
        this.recommendTokenCodec = recommendTokenCodec;
        this.userDirectory = userDirectory;
    }

    public FeedAuthorView profile(String viewerPublicId, String token) {
        RecommendTokenCodec.Payload payload = recommendTokenCodec.verify(token, viewerPublicId);
        return userDirectory.findByPublicId(payload.targetPublicId())
                .map(RecommendProfileService::toView)
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND));
    }

    private static FeedAuthorView toView(UserDirectory.AuthorView author) {
        String avatarUrl = author.avatarVersion() == null ? null
                : "/api/v1/user/avatar/" + author.publicId() + "?v=" + author.avatarVersion();
        return new FeedAuthorView(author.publicId(), author.nickname(), avatarUrl);
    }
}
