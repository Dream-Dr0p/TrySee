package com.vt.web.common;

/**
 * 对外统一响应体。字段与契约中的 PlainResponse 保持一致，便于异常分支与正常分支同构。
 */
public record Result<T>(int code, String message, String i18nKey, T data, String traceId) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(ErrorCode.OK.code(), ErrorCode.OK.defaultMessage(), null, data, TraceIdFilter.current());
    }

    public static <T> Result<T> fail(ErrorCode errorCode) {
        return fail(errorCode, errorCode.defaultMessage());
    }

    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.code(), message, errorCode.i18nKey(), null, TraceIdFilter.current());
    }
}
