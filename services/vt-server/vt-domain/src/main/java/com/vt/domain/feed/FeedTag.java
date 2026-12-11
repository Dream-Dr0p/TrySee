package com.vt.domain.feed;

/**
 * 推荐卡片上的兴趣标签。只带展示需要的字段，不含内部主键。
 */
public record FeedTag(String publicId, String code, String nameZh, String nameEn, boolean enabled) {
}
