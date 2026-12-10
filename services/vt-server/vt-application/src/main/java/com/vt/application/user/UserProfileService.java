package com.vt.application.user;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.interest.InterestTagRepository;
import com.vt.domain.user.User;
import com.vt.domain.user.UserAvatarRepository;
import com.vt.domain.user.UserProfileView;
import com.vt.domain.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/**
 * 资料与兴趣编排。profileCompleted 不落库，由「昵称非空 且 兴趣数 ≥ 1」实时推导。
 */
@Service
public class UserProfileService {

    private static final int MAX_INTERESTS = 10;

    private final UserRepository userRepository;
    private final InterestTagRepository interestTagRepository;
    private final UserAvatarRepository userAvatarRepository;

    public UserProfileService(UserRepository userRepository, InterestTagRepository interestTagRepository,
                              UserAvatarRepository userAvatarRepository) {
        this.userRepository = userRepository;
        this.interestTagRepository = interestTagRepository;
        this.userAvatarRepository = userAvatarRepository;
    }

    public UserProfileView getProfile(long userId) {
        User user = requireUser(userId);
        List<InterestTag> interests = userRepository.findInterests(userId);
        String avatarVersion = userAvatarRepository.findSha256(userId)
                .map(sha -> sha.substring(0, Math.min(8, sha.length())))
                .orElse(null);
        boolean completed = user.hasNickname() && !interests.isEmpty();
        return new UserProfileView(user.publicId(), user.nickname(), user.bio(), avatarVersion, completed, interests);
    }

    @Transactional
    public UserProfileView updateProfile(long userId, String nickname, String bio) {
        User user = requireUser(userId);
        user.updateProfile(nickname, bio);
        userRepository.updateProfile(userId, user.nickname(), user.bio());
        return getProfile(userId);
    }

    public List<InterestTag> getInterests(long userId) {
        return userRepository.findInterests(userId);
    }

    @Transactional
    public List<InterestTag> updateInterests(long userId, List<String> tagPublicIds) {
        List<String> publicIds = tagPublicIds == null ? List.of() : tagPublicIds.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .distinct()
                .toList();
        if (publicIds.isEmpty() || publicIds.size() > MAX_INTERESTS) {
            throw new DomainException(DomainError.INTEREST_COUNT_INVALID);
        }
        List<InterestTag> tags = interestTagRepository.findByPublicIds(publicIds);
        boolean unavailable = tags.size() != publicIds.size() || tags.stream().anyMatch(tag -> !tag.enabled());
        if (unavailable) {
            throw new DomainException(DomainError.INTEREST_TAG_UNAVAILABLE);
        }
        userRepository.replaceInterests(userId, tags.stream().map(InterestTag::id).toList());
        return tags;
    }

    private User requireUser(long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND, "用户不存在"));
    }
}
