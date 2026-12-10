package com.vt.infrastructure.persistence.po;

/**
 * 头像查询行，只用于二进制读取。
 */
public class UserAvatarRow {

    private byte[] imageJpeg;
    private String sha256;

    public byte[] getImageJpeg() {
        return imageJpeg;
    }

    public void setImageJpeg(byte[] imageJpeg) {
        this.imageJpeg = imageJpeg;
    }

    public String getSha256() {
        return sha256;
    }

    public void setSha256(String sha256) {
        this.sha256 = sha256;
    }
}
