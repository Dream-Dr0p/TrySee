package com.vt.infrastructure.sms;

import com.vt.application.port.SmsCodeSender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 开发环境短信发送：不真正发短信，固定验证码打印到日志。
 */
@Component
public class DevSmsCodeSender implements SmsCodeSender {

    private static final Logger log = LoggerFactory.getLogger(DevSmsCodeSender.class);

    private final String devCode;

    public DevSmsCodeSender(@Value("${app.sms.dev-code:123456}") String devCode) {
        this.devCode = devCode;
    }

    @Override
    public String send(String phone) {
        log.info("dev sms code for {} = {}", mask(phone), devCode);
        return devCode;
    }

    private String mask(String phone) {
        return phone == null || phone.length() < 7 ? "***" : phone.substring(0, 3) + "****" + phone.substring(7);
    }
}
