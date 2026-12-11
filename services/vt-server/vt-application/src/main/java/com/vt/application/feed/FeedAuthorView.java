package com.vt.application.feed;

/**
 * 作者最小公开资料视图：只给 publicId / nickname / avatarUrl，不含手机号与内部状态。
 */
public record FeedAuthorView(String publicId, String nickname, String avatarUrl) {
}
