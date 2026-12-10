package com.vt.application.user;

import com.vt.application.port.AvatarProcessor;
import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;
import com.vt.domain.user.UserAvatar;
import com.vt.domain.user.UserAvatarRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 头像上传与读取。源文件 ≤2MB，归一化为 JPEG 后入库。
 */
@Service
public class UserAvatarService {

    public static final int MAX_SOURCE_BYTES = 2 * 1024 * 1024;

    private final UserAvatarRepository userAvatarRepository;
    private final AvatarProcessor avatarProcessor;

    public UserAvatarService(UserAvatarRepository userAvatarRepository, AvatarProcessor avatarProcessor) {
        this.userAvatarRepository = userAvatarRepository;
        this.avatarProcessor = avatarProcessor;
    }

    @Transactional
    public String upload(long userId, byte[] raw) {
        if (raw == null || raw.length == 0) {
            throw new DomainException(DomainError.AVATAR_INVALID, "请选择头像文件");
        }
        if (raw.length > MAX_SOURCE_BYTES) {
            throw new DomainException(DomainError.AVATAR_INVALID, "头像不能超过 2MB");
        }
        byte[] jpeg = avatarProcessor.toJpeg(raw);
        String sha256 = sha256(jpeg);
        userAvatarRepository.save(userId, jpeg, sha256);
        return sha256;
    }

    public UserAvatar load(String userPublicId) {
        return userAvatarRepository.findByUserPublicId(userPublicId)
                .orElseThrow(() -> new DomainException(DomainError.NOT_FOUND, "头像不存在"));
    }

    private String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
