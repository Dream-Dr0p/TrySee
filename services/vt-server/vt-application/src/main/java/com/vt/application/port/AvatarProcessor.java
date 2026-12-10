package com.vt.application.port;

/**
 * 头像归一化：校验图片、缩放并重编码为 JPEG（剥离 EXIF）。
 */
public interface AvatarProcessor {

    byte[] toJpeg(byte[] raw);
}
