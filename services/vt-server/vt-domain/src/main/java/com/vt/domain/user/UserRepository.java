package com.vt.domain.user;

import com.vt.domain.interest.InterestTag;

import java.util.List;
import java.util.Optional;

/**
 * 用户聚合仓储端口。兴趣关系属于用户聚合的一部分，一并由本端口维护。
 */
public interface UserRepository {

    Optional<User> findByPhoneHash(String phoneHash);

    Optional<User> findById(long id);

    User create(User user);

    void updateProfile(long userId, String nickname, String bio);

    void replaceInterests(long userId, List<Long> tagIds);

    List<InterestTag> findInterests(long userId);

    int countInterests(long userId);

    void incrementTokenVersion(long userId);

    int currentTokenVersion(long userId);
}
