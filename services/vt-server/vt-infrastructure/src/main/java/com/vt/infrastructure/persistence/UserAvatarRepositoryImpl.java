package com.vt.infrastructure.persistence;

import com.vt.domain.user.UserAvatar;
import com.vt.domain.user.UserAvatarRepository;
import com.vt.infrastructure.persistence.mapper.UserAvatarMapper;
import com.vt.infrastructure.persistence.po.UserAvatarRow;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class UserAvatarRepositoryImpl implements UserAvatarRepository {

    private final UserAvatarMapper mapper;

    public UserAvatarRepositoryImpl(UserAvatarMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public void save(long userId, byte[] jpeg, String sha256) {
        mapper.upsert(userId, jpeg, sha256);
    }

    @Override
    public Optional<String> findSha256(long userId) {
        return Optional.ofNullable(mapper.findSha256(userId));
    }

    @Override
    public Optional<UserAvatar> findByUserPublicId(String userPublicId) {
        UserAvatarRow row = mapper.findByUserPublicId(userPublicId);
        if (row == null) {
            return Optional.empty();
        }
        return Optional.of(new UserAvatar(row.getImageJpeg(), row.getSha256()));
    }
}
