package com.vt.application.port;

/**
 * 令牌解析失败。expired 用于区分「过期」与「无效」。
 */
public class TokenInvalidException extends RuntimeException {

    private final boolean expired;

    public TokenInvalidException(boolean expired, Throwable cause) {
        super(expired ? "token expired" : "token invalid", cause);
        this.expired = expired;
    }

    public boolean expired() {
        return expired;
    }
}
