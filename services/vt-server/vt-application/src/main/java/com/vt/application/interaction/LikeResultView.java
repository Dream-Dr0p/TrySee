package com.vt.application.interaction;

/**
 * 点赞结果。对外只给模糊区间，不暴露精确计数。
 */
public record LikeResultView(boolean liked, String likeLevel) {
}
