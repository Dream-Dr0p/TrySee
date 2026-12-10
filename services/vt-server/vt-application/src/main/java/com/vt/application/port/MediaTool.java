package com.vt.application.port;

import java.nio.file.Path;

/**
 * 媒体处理端口（ffprobe / ffmpeg）。实现必须用参数数组调用，禁止拼命令行字符串。
 */
public interface MediaTool {

    /** 读取时长与容器格式；无法解析时抛 {@link MediaToolException}。 */
    MediaProbe probe(Path file);

    /** 转出 720p H.264 + AAC MP4。 */
    void transcode(Path input, Path output);

    /** 抽取首帧封面；失败返回 false 由调用方决定是否用占位图。 */
    boolean extractCover(Path input, Path output);

    record MediaProbe(long durationMs, String container, boolean hasVideo, boolean hasAudio) {
    }
}
