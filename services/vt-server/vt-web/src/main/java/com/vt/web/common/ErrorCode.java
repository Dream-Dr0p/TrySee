package com.vt.web.common;

/**
 * 全局错误码。分段：0 成功｜1xxx 参数｜2xxx 认证｜3xxx 权限｜4xxx 资源｜5xxx 业务状态｜9xxx 系统。
 */
public enum ErrorCode {

    OK(0, "ok", null),
    PARAM_INVALID(1001, "参数不合法", "error.param.invalid"),
    INTEREST_COUNT_INVALID(1002, "兴趣需选择 1–10 个", "error.interest.countInvalid"),
    AVATAR_INVALID(1003, "头像仅支持 JPEG/PNG 且不超过 2MB", "error.avatar.invalid"),

    UNAUTHORIZED(2001, "未登录或凭证已失效", "error.auth.unauthorized"),
    BAD_CREDENTIALS(2002, "账号或密码错误", "error.auth.badCredentials"),
    TOKEN_EXPIRED(2003, "登录已过期，请重新登录", "error.auth.expired"),
    SMS_CODE_INVALID(2004, "验证码错误或已过期", "error.auth.smsCodeInvalid"),
    SMS_SEND_TOO_FREQUENT(2005, "验证码发送过于频繁", "error.auth.smsTooFrequent"),

    CLIENT_TYPE_MISMATCH(3001, "令牌与接口所属端不匹配", "error.auth.clientTypeMismatch"),
    FORBIDDEN(3002, "无权访问该资源", "error.auth.forbidden"),

    NOT_FOUND(4001, "资源不存在", "error.resource.notFound"),
    INTEREST_TAG_UNAVAILABLE(4002, "存在不可用的兴趣标签", "error.interest.unavailable"),
    FEED_SESSION_EXPIRED(4100, "推荐会话已过期，请刷新", "error.feed.sessionExpired"),

    STATE_CONFLICT(5001, "当前状态不允许该操作", "error.state.conflict"),
    NOTE_LIMIT_REACHED(5003, "附言已达上限（最多 3 条）", "error.chat.noteLimitReached"),
    DUPLICATE_APPROVER(5005, "复核人不能与第一签为同一人", "error.review.duplicateApprover"),

    VIDEO_STATE_INVALID(6001, "当前状态不允许该操作", "error.video.stateInvalid"),
    VIDEO_UPLOAD_INVALID(6002, "上传参数或对象校验失败", "error.video.uploadInvalid"),
    VIDEO_TAG_INVALID(6003, "视频标签不可用或数量不合法", "error.video.tagInvalid"),

    RECOMMEND_TOKEN_INVALID(7001, "推荐令牌无效或已过期", "error.recommend.tokenInvalid"),
    COMMENT_INVALID(7002, "评论内容或父评论不合法", "error.comment.invalid"),

    RATE_LIMITED(5029, "请求过于频繁，请稍后再试", "error.rate.limited"),
    SYSTEM_ERROR(9000, "系统繁忙，请稍后再试", "error.system");

    private final int code;
    private final String defaultMessage;
    private final String i18nKey;

    ErrorCode(int code, String defaultMessage, String i18nKey) {
        this.code = code;
        this.defaultMessage = defaultMessage;
        this.i18nKey = i18nKey;
    }

    public int code() {
        return code;
    }

    public String defaultMessage() {
        return defaultMessage;
    }

    public String i18nKey() {
        return i18nKey;
    }
}
