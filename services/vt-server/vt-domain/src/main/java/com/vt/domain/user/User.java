package com.vt.domain.user;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;

/**
 * 用户聚合。private 构造 + static 工厂，状态只能通过方法变更。
 */
public final class User {

    private static final int NICKNAME_MAX = 20;
    private static final int BIO_MAX = 200;

    private final long id;
    private final String publicId;
    private final String phoneHash;
    private final String phoneCipher;
    private final int status;
    private final int tokenVersion;
    private String nickname;
    private String bio;

    private User(long id, String publicId, String phoneHash, String phoneCipher,
                 String nickname, String bio, int status, int tokenVersion) {
        this.id = id;
        this.publicId = publicId;
        this.phoneHash = phoneHash;
        this.phoneCipher = phoneCipher;
        this.nickname = nickname;
        this.bio = bio;
        this.status = status;
        this.tokenVersion = tokenVersion;
    }

    /** 登录即注册：新用户昵称留空，资料未完成。 */
    public static User register(String publicId, String phoneHash, String phoneCipher) {
        requireText(publicId, "publicId");
        requireText(phoneHash, "phoneHash");
        requireText(phoneCipher, "phoneCipher");
        return new User(0L, publicId, phoneHash, phoneCipher, "", null, 0, 0);
    }

    public static User restore(long id, String publicId, String phoneHash, String phoneCipher,
                               String nickname, String bio, int status, int tokenVersion) {
        requireText(publicId, "publicId");
        requireText(phoneHash, "phoneHash");
        return new User(id, publicId, phoneHash, phoneCipher, nickname, bio, status, tokenVersion);
    }

    public void updateProfile(String nickname, String bio) {
        if (nickname == null || nickname.isBlank() || nickname.trim().length() > NICKNAME_MAX) {
            throw new DomainException(DomainError.PARAM_INVALID, "昵称需为 1–20 个字符");
        }
        if (bio != null && bio.length() > BIO_MAX) {
            throw new DomainException(DomainError.PARAM_INVALID, "简介不能超过 200 个字符");
        }
        this.nickname = nickname.trim();
        this.bio = bio == null || bio.isBlank() ? null : bio.trim();
    }

    public boolean hasNickname() {
        return nickname != null && !nickname.isBlank();
    }

    public boolean isBanned() {
        return status == 1;
    }

    public long id() {
        return id;
    }

    public String publicId() {
        return publicId;
    }

    public String phoneHash() {
        return phoneHash;
    }

    public String phoneCipher() {
        return phoneCipher;
    }

    public String nickname() {
        return nickname;
    }

    public String bio() {
        return bio;
    }

    public int status() {
        return status;
    }

    public int tokenVersion() {
        return tokenVersion;
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new DomainException(DomainError.PARAM_INVALID, field + " 不能为空");
        }
    }
}
