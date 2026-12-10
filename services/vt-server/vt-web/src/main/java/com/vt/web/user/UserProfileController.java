package com.vt.web.user;

import com.vt.application.user.UserAvatarService;
import com.vt.application.user.UserProfileService;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.interest.InterestTag;
import com.vt.domain.user.UserAvatar;
import com.vt.domain.user.UserProfileView;
import com.vt.web.api.UserProfileApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.Avatar;
import com.vt.web.dto.AvatarResponse;
import com.vt.web.dto.Profile;
import com.vt.web.dto.ProfileResponse;
import com.vt.web.dto.TagListResponse;
import com.vt.web.dto.UpdateInterestsRequest;
import com.vt.web.dto.UpdateProfileRequest;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

/**
 * 资料、兴趣与头像。头像只返回同源相对路径，不接受任何外链。
 */
@RestController
public class UserProfileController implements UserProfileApi {

    private final UserProfileService userProfileService;
    private final UserAvatarService userAvatarService;

    public UserProfileController(UserProfileService userProfileService, UserAvatarService userAvatarService) {
        this.userProfileService = userProfileService;
        this.userAvatarService = userAvatarService;
    }

    @Override
    public ResponseEntity<ProfileResponse> getMyProfile() {
        return ResponseEntity.ok(profileResponse(userProfileService.getProfile(currentUserId())));
    }

    @Override
    public ResponseEntity<ProfileResponse> updateMyProfile(UpdateProfileRequest request) {
        UserProfileView view = userProfileService.updateProfile(
                currentUserId(), request.getNickname(), request.getBio());
        return ResponseEntity.ok(profileResponse(view));
    }

    @Override
    public ResponseEntity<TagListResponse> getMyInterests() {
        return ResponseEntity.ok(tagListResponse(userProfileService.getInterests(currentUserId())));
    }

    @Override
    public ResponseEntity<TagListResponse> updateMyInterests(UpdateInterestsRequest request) {
        return ResponseEntity.ok(tagListResponse(
                userProfileService.updateInterests(currentUserId(), request.getTagPublicIds())));
    }

    @Override
    public ResponseEntity<AvatarResponse> uploadMyAvatar(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new DomainException(DomainError.AVATAR_INVALID, "请选择头像文件");
        }
        byte[] raw;
        try {
            raw = file.getBytes();
        } catch (IOException ex) {
            throw new DomainException(DomainError.AVATAR_INVALID, "头像文件读取失败");
        }
        String sha256 = userAvatarService.upload(currentUserId(), raw);

        Avatar avatar = new Avatar();
        avatar.setAvatarUrl(avatarUrl(currentPrincipal().publicId(), sha256));
        AvatarResponse response = new AvatarResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(avatar);
        return ResponseEntity.ok(response);
    }

    @Override
    public ResponseEntity<Resource> getUserAvatar(String publicId, String v) {
        UserAvatar avatar = userAvatarService.load(publicId);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic())
                .eTag(avatar.sha256())
                .body(new ByteArrayResource(avatar.bytes()));
    }

    private ProfileResponse profileResponse(UserProfileView view) {
        Profile profile = new Profile();
        profile.setPublicId(view.publicId());
        profile.setNickname(view.nickname());
        profile.setBio(view.bio());
        profile.setProfileCompleted(view.profileCompleted());
        if (view.avatarVersion() != null) {
            profile.setAvatarUrl(avatarUrl(view.publicId(), view.avatarVersion()));
        }
        profile.setInterests(view.interests().stream().map(UserProfileController::toDto).toList());

        ProfileResponse response = new ProfileResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(profile);
        return response;
    }

    private TagListResponse tagListResponse(List<InterestTag> tags) {
        TagListResponse response = new TagListResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        response.setData(tags.stream().map(UserProfileController::toDto).toList());
        return response;
    }

    private static com.vt.web.dto.InterestTag toDto(InterestTag tag) {
        com.vt.web.dto.InterestTag dto = new com.vt.web.dto.InterestTag();
        dto.setPublicId(tag.publicId());
        dto.setCode(tag.code());
        dto.setName(tag.nameZh());
        dto.setNameEn(tag.nameEn());
        dto.setEnabled(tag.enabled());
        return dto;
    }

    private String avatarUrl(String publicId, String sha256) {
        String version = sha256.substring(0, Math.min(8, sha256.length()));
        return "/api/v1/user/avatar/" + publicId + "?v=" + version;
    }

    private long currentUserId() {
        return currentPrincipal().id();
    }

    private com.vt.web.security.AuthPrincipal currentPrincipal() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (authentication == null
                || !(authentication.getPrincipal() instanceof com.vt.web.security.AuthPrincipal principal)) {
            throw new com.vt.web.common.BizException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }
}
