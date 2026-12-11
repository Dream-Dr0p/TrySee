package com.vt.infrastructure.persistence;

import com.vt.application.port.UserDirectory;
import com.vt.infrastructure.persistence.mapper.UserAvatarMapper;
import com.vt.infrastructure.persistence.mapper.UserMapper;
import com.vt.infrastructure.persistence.po.AvatarVersionRow;
import com.vt.infrastructure.persistence.po.UserPO;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 作者最小公开资料读取：只取昵称与头像版本号，绝不返回手机号。
 */
@Repository
public class UserDirectoryImpl implements UserDirectory {

    private final UserMapper userMapper;
    private final UserAvatarMapper userAvatarMapper;

    public UserDirectoryImpl(UserMapper userMapper, UserAvatarMapper userAvatarMapper) {
        this.userMapper = userMapper;
        this.userAvatarMapper = userAvatarMapper;
    }

    @Override
    public Optional<AuthorView> findByPublicId(String publicId) {
        UserPO po = userMapper.findByPublicId(publicId);
        if (po == null) {
            return Optional.empty();
        }
        return Optional.of(new AuthorView(po.getId(), po.getPublicId(), po.getNickname(),
                version(userAvatarMapper.findSha256(po.getId()))));
    }

    @Override
    public List<AuthorView> findByIds(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        List<Long> ids = userIds.stream().distinct().toList();
        Map<Long, String> versions = new HashMap<>();
        for (AvatarVersionRow row : userAvatarMapper.findSha256ByUserIds(ids)) {
            versions.put(row.getUserId(), version(row.getSha256()));
        }
        return userMapper.findByIds(ids).stream()
                .map(po -> new AuthorView(po.getId(), po.getPublicId(), po.getNickname(),
                        versions.get(po.getId())))
                .toList();
    }

    @Override
    public Instant registeredAt(long userId) {
        LocalDateTime createdAt = userMapper.selectCreatedAt(userId);
        return createdAt == null ? null : createdAt.toInstant(ZoneOffset.UTC);
    }

    private static String version(String sha256) {
        return sha256 == null ? null : sha256.substring(0, Math.min(8, sha256.length()));
    }
}
