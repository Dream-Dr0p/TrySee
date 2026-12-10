package com.vt.domain.user;

import java.util.Optional;

/**
 * 头像仓储端口：写入重编码后的 JPEG 字节，读取时只按 userPublicId 暴露。
 */
public interface UserAvatarRepository {

    void save(long userId, byte[] jpeg, String sha256);

    Optional<String> findSha256(long userId);

    Optional<UserAvatar> findByUserPublicId(String userPublicId);
}
