package com.vt.application.port;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 作者最小公开资料与注册时间。头像只给版本号，URL 由接口层拼同源相对路径。
 */
public interface UserDirectory {

    Optional<AuthorView> findByPublicId(String publicId);

    List<AuthorView> findByIds(Collection<Long> userIds);

    /** 冷启动判定用；用户不存在返回 null。 */
    Instant registeredAt(long userId);

    record AuthorView(long userId, String publicId, String nickname, String avatarVersion) {
    }
}
