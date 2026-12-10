package com.vt.application.port;

/**
 * 短信通道端口。开发实现只打印固定验证码，不真正发短信。
 */
public interface SmsCodeSender {

    /** 发送验证码并返回实际下发的验证码。 */
    String send(String phone);
}
