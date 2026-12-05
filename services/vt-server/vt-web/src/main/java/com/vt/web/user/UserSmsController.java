package com.vt.web.user;

import com.vt.infrastructure.sms.DevSmsCodeStore;
import com.vt.web.api.UserSmsApi;
import com.vt.web.common.ErrorCode;
import com.vt.web.common.TraceIdFilter;
import com.vt.web.dto.PlainResponse;
import com.vt.web.dto.SmsCodeRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户端短信验证码。迭代 0 已打通「前端 → 代理 → 控制器 → Redis」全链路。
 */
@RestController
public class UserSmsController implements UserSmsApi {

    private final DevSmsCodeStore smsCodeStore;

    public UserSmsController(DevSmsCodeStore smsCodeStore) {
        this.smsCodeStore = smsCodeStore;
    }

    @Override
    public ResponseEntity<PlainResponse> sendSmsCode(SmsCodeRequest request) {
        smsCodeStore.issue(request.getPhone());

        PlainResponse response = new PlainResponse();
        response.setCode(ErrorCode.OK.code());
        response.setMessage(ErrorCode.OK.defaultMessage());
        response.setTraceId(TraceIdFilter.current());
        return ResponseEntity.ok(response);
    }
}
