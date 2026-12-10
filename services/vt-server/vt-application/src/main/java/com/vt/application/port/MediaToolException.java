package com.vt.application.port;

/**
 * ffmpeg / ffprobe 执行失败（非零退出、超时或输出不可解析）。
 */
public class MediaToolException extends RuntimeException {

    public MediaToolException(String message) {
        super(message);
    }

    public MediaToolException(String message, Throwable cause) {
        super(message, cause);
    }
}
