package com.vt.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.user.User;
import com.vt.domain.user.UserRepository;
import com.vt.infrastructure.persistence.mapper.UserInterestMapper;
import com.vt.infrastructure.persistence.mapper.UserMapper;
import com.vt.infrastructure.persistence.po.InterestTagPO;
import com.vt.infrastructure.persistence.po.UserPO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class UserRepositoryImpl implements UserRepository {

    private final UserMapper userMapper;
    private final UserInterestMapper userInterestMapper;

    public UserRepositoryImpl(UserMapper userMapper, UserInterestMapper userInterestMapper) {
        this.userMapper = userMapper;
        this.userInterestMapper = userInterestMapper;
    }

    @Override
    public Optional<User> findByPhoneHash(String phoneHash) {
        UserPO po = userMapper.selectOne(Wrappers.<UserPO>lambdaQuery()
                .eq(UserPO::getPhoneHash, phoneHash)
                .isNull(UserPO::getDeletedAt));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Optional<User> findById(long id) {
        UserPO po = userMapper.selectById(id);
        if (po == null || po.getDeletedAt() != null) {
            return Optional.empty();
        }
        return Optional.of(toDomain(po));
    }

    @Override
    public User create(User user) {
        UserPO po = new UserPO();
        po.setPublicId(user.publicId());
        po.setPhoneHash(user.phoneHash());
        po.setPhoneCipher(user.phoneCipher());
        po.setNickname(user.nickname());
        po.setBio(user.bio());
        po.setStatus(user.status());
        po.setTokenVersion(user.tokenVersion());
        try {
            userMapper.insert(po);
            return toDomain(po);
        } catch (DuplicateKeyException ex) {
            UserPO existing = userMapper.selectOne(Wrappers.<UserPO>lambdaQuery()
                    .eq(UserPO::getPhoneHash, user.phoneHash()));
            if (existing == null) {
                throw ex;
            }
            return toDomain(existing);
        }
    }

    @Override
    public void updateProfile(long userId, String nickname, String bio) {
        userMapper.update(null, Wrappers.<UserPO>lambdaUpdate()
                .eq(UserPO::getId, userId)
                .set(UserPO::getNickname, nickname)
                .set(UserPO::getBio, bio));
    }

    @Override
    public void replaceInterests(long userId, List<Long> tagIds) {
        userInterestMapper.deleteByUserId(userId);
        if (!tagIds.isEmpty()) {
            userInterestMapper.insertBatch(userId, tagIds);
        }
    }

    @Override
    public List<InterestTag> findInterests(long userId) {
        return userInterestMapper.findTagsByUserId(userId).stream().map(this::toDomain).toList();
    }

    @Override
    public int countInterests(long userId) {
        return userInterestMapper.countByUserId(userId);
    }

    @Override
    public void incrementTokenVersion(long userId) {
        userMapper.update(null, Wrappers.<UserPO>lambdaUpdate()
                .eq(UserPO::getId, userId)
                .setSql("token_version = token_version + 1"));
    }

    @Override
    public int currentTokenVersion(long userId) {
        Integer version = userMapper.selectTokenVersion(userId);
        return version == null ? -1 : version;
    }

    private User toDomain(UserPO po) {
        return User.restore(
                po.getId(),
                po.getPublicId(),
                po.getPhoneHash(),
                po.getPhoneCipher(),
                po.getNickname(),
                po.getBio(),
                po.getStatus() == null ? 0 : po.getStatus(),
                po.getTokenVersion() == null ? 0 : po.getTokenVersion());
    }

    private InterestTag toDomain(InterestTagPO po) {
        return InterestTag.restore(
                po.getId(),
                po.getPublicId(),
                po.getCode(),
                po.getNameZh(),
                po.getNameEn(),
                po.getSort() == null ? 0 : po.getSort(),
                Boolean.TRUE.equals(po.getEnabled()));
    }
}
