package com.vt.application.port;

/**
 * 对象存储不可用或对象缺失。由调用方翻译成业务错误码。
 */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
