package com.vt.domain.user;

/**
 * 头像字节与其摘要。头像只存数据库，不存 URL。
 */
public record UserAvatar(byte[] bytes, String sha256) {
}
