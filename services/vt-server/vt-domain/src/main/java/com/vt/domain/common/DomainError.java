package com.vt.domain.common;

/**
 * 领域错误。命名与 web 层 ErrorCode 对齐，由接口层按名称翻译成对外错误码。
 */
public enum DomainError {
    PARAM_INVALID,
    UNAUTHORIZED,
    INTEREST_COUNT_INVALID,
    INTEREST_TAG_UNAVAILABLE,
    SMS_CODE_INVALID,
    SMS_SEND_TOO_FREQUENT,
    AVATAR_INVALID,
    VIDEO_STATE_INVALID,
    VIDEO_UPLOAD_INVALID,
    VIDEO_TAG_INVALID,
    NOT_FOUND,
    STATE_CONFLICT
}
