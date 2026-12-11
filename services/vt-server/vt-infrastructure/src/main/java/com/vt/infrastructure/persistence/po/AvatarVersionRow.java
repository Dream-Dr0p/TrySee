package com.vt.infrastructure.persistence.po;

/**
 * 头像版本号查询行：只取摘要，不取二进制。
 */
public class AvatarVersionRow {

    private Long userId;
    private String sha256;

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getSha256() {
        return sha256;
    }

    public void setSha256(String sha256) {
        this.sha256 = sha256;
    }
}
