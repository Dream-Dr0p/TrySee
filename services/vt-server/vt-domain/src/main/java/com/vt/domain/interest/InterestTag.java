package com.vt.domain.interest;

import com.vt.domain.common.DomainError;
import com.vt.domain.common.DomainException;

/**
 * 兴趣词。迭代 1 只允许停用，不提供删除。
 */
public final class InterestTag {

    private static final int NAME_ZH_MAX = 16;
    private static final int NAME_EN_MAX = 32;

    private final long id;
    private final String publicId;
    private final String code;
    private final int sort;
    private String nameZh;
    private String nameEn;
    private boolean enabled;

    private InterestTag(long id, String publicId, String code, String nameZh, String nameEn,
                        int sort, boolean enabled) {
        this.id = id;
        this.publicId = publicId;
        this.code = code;
        this.nameZh = nameZh;
        this.nameEn = nameEn;
        this.sort = sort;
        this.enabled = enabled;
    }

    public static InterestTag create(String publicId, String code, String nameZh, String nameEn, int sort) {
        requireText(publicId, "publicId");
        requireText(code, "code");
        validateNames(nameZh, nameEn);
        return new InterestTag(0L, publicId, code, nameZh.trim(), trimToEmpty(nameEn), sort, true);
    }

    public static InterestTag restore(long id, String publicId, String code, String nameZh, String nameEn,
                                      int sort, boolean enabled) {
        return new InterestTag(id, publicId, code, nameZh, nameEn, sort, enabled);
    }

    public void rename(String nameZh, String nameEn) {
        validateNames(nameZh, nameEn);
        this.nameZh = nameZh.trim();
        this.nameEn = trimToEmpty(nameEn);
    }

    public void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public long id() {
        return id;
    }

    public String publicId() {
        return publicId;
    }

    public String code() {
        return code;
    }

    public String nameZh() {
        return nameZh;
    }

    public String nameEn() {
        return nameEn;
    }

    public int sort() {
        return sort;
    }

    public boolean enabled() {
        return enabled;
    }

    private static void validateNames(String nameZh, String nameEn) {
        if (nameZh == null || nameZh.isBlank() || nameZh.trim().length() > NAME_ZH_MAX) {
            throw new DomainException(DomainError.PARAM_INVALID, "中文名需为 1–16 个字符");
        }
        if (nameEn != null && nameEn.trim().length() > NAME_EN_MAX) {
            throw new DomainException(DomainError.PARAM_INVALID, "英文名不能超过 32 个字符");
        }
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new DomainException(DomainError.PARAM_INVALID, field + " 不能为空");
        }
    }
}
